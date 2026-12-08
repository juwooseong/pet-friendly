package com.petspot.infrastructure.publicdata.kcisa;

import com.petspot.domain.place.entity.Place;
import com.petspot.domain.place.repository.PlaceRepository;
import com.petspot.infrastructure.publicdata.kcisa.KcisaPetFacilityMapper.KcisaPlace;
import lombok.extern.slf4j.Slf4j;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.nio.file.Path;
import java.time.ZonedDateTime;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * 문화정보원 반려동물 동반 문화시설 CSV를 장소로 들여온다 (TSK-DATA-016, ADR-016). 1회성 데이터라 정기 배치가 아니라 수동 실행.
 *
 * <ol>
 *   <li>대상 행만 장소 값으로 바꾼다({@link KcisaPetFacilityMapper}).</li>
 *   <li>300m 안에 이름이 같은(한쪽이 다른 쪽을 포함) TourAPI 장소가 있으면 새로 만들지 않고 <b>비어 있는 정책 칸만</b> 채운다.</li>
 *   <li>아니면 {@code kcisa:} ID로 새 장소를 만들거나, 예전에 들여온 장소면 다시 반영한다.</li>
 * </ol>
 *
 * <p>{@code dryRun}이면 같은 처리를 한 뒤 저장하지 않고 되돌린다(결과 수만 확인).
 */
@Slf4j
@Service
public class KcisaPetFacilityImportService {

    /** 같은 장소로 볼 최대 거리 */
    static final double MATCH_DISTANCE_METERS = 300.0;

    private static final GeometryFactory GEOMETRY_FACTORY = new GeometryFactory(new PrecisionModel(), 4326);

    private final KcisaPetFacilityMapper mapper;
    private final PlaceRepository placeRepository;
    private final TransactionTemplate transaction;

    public KcisaPetFacilityImportService(KcisaPetFacilityMapper mapper, PlaceRepository placeRepository,
                                         PlatformTransactionManager transactionManager) {
        this.mapper = mapper;
        this.placeRepository = placeRepository;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    public ImportResult importFile(Path file, boolean dryRun) throws IOException {
        return importRows(KcisaCsvReader.read(file), dryRun);
    }

    public ImportResult importRows(List<Map<String, String>> rows, boolean dryRun) {
        ImportResult result = transaction.execute(status -> {
            ImportResult r = process(rows);
            if (dryRun) {
                status.setRollbackOnly();
            }
            return r;
        });
        log.info("[KCISA IMPORT] {}{}", dryRun ? "(dry-run, 저장 안 함) " : "", result);
        return result;
    }

    private ImportResult process(List<Map<String, String>> rows) {
        ZonedDateTime now = ZonedDateTime.now();
        Set<String> seen = new HashSet<>();
        int targets = 0;
        int duplicates = 0;
        int created = 0;
        int updated = 0;
        int matched = 0;
        int policyFilled = 0;

        for (Map<String, String> row : rows) {
            Optional<KcisaPlace> mapped = mapper.map(row);
            if (mapped.isEmpty()) {
                continue;
            }
            KcisaPlace k = mapped.get();
            targets++;
            if (!seen.add(k.publicDataId())) {
                duplicates++; // 같은 파일 안에 같은 시설(이름·주소)이 두 번
                continue;
            }

            Optional<Place> tourApiPlace = findSameTourApiPlace(k);
            if (tourApiPlace.isPresent()) {
                matched++;
                List<String> filled = tourApiPlace.get().fillMissingPetPolicyFromKcisa(k.maxWeightLimitKg(),
                        k.allowedSizes(), k.indoorAllowed(), k.outdoorAllowed(), k.policyDetail());
                if (!filled.isEmpty()) {
                    policyFilled++;
                }
                continue;
            }

            Point location = GEOMETRY_FACTORY.createPoint(new Coordinate(k.longitude(), k.latitude()));
            Optional<Place> existing = placeRepository.findByPublicDataId(k.publicDataId());
            Place place = existing.orElseGet(() -> Place.builder()
                    .publicDataId(k.publicDataId())
                    .dataSource(Place.DATA_SOURCE_KCISA)
                    .name(k.name())
                    .category(k.category())
                    .categoryName(k.categoryName())
                    .address(k.address())
                    .location(location)
                    .latitude(k.latitude())
                    .longitude(k.longitude())
                    .build());
            place.applyKcisaInfo(k.name(), k.category(), k.categoryName(), k.address(), location, k.latitude(),
                    k.longitude(), k.phone(), k.operatingHours(), k.description(), k.detailInfo(),
                    k.maxWeightLimitKg(), k.allowedSizes(), k.indoorAllowed(), k.outdoorAllowed(), k.policyDetail(),
                    k.writtenAt(), now);
            if (existing.isPresent()) {
                updated++;
            } else {
                placeRepository.save(place);
                created++;
            }
        }
        return new ImportResult(rows.size(), targets, duplicates, created, updated, matched, policyFilled);
    }

    /** 300m 안의 TourAPI 장소 중 이름이 같은(한쪽이 다른 쪽을 포함) 가장 가까운 곳 */
    private Optional<Place> findSameTourApiPlace(KcisaPlace k) {
        String name = normalizeName(k.name());
        return placeRepository.findTourApiPlacesNear(k.latitude(), k.longitude(), MATCH_DISTANCE_METERS).stream()
                .filter(p -> isSameName(name, normalizeName(p.getName())))
                .min(Comparator.comparingDouble(p -> squaredDistance(p, k)));
    }

    /** 띄어쓰기·괄호·기호와 "주식회사"를 빼고 소문자로 */
    static String normalizeName(String name) {
        return name.replaceAll("주식회사|\\(주\\)", "")
                .replaceAll("[\\s()\\[\\]·\\-_.,&'\"]", "")
                .toLowerCase();
    }

    /** 한쪽이 다른 쪽을 포함하면 같은 이름. 한 글자 이름은 우연히 겹치기 쉬워 같은 경우만 */
    static boolean isSameName(String a, String b) {
        if (a.isEmpty() || b.isEmpty()) {
            return false;
        }
        if (Math.min(a.length(), b.length()) < 2) {
            return a.equals(b);
        }
        return a.contains(b) || b.contains(a);
    }

    private static double squaredDistance(Place p, KcisaPlace k) {
        double dLat = p.getLatitude() - k.latitude();
        double dLon = (p.getLongitude() - k.longitude()) * Math.cos(Math.toRadians(k.latitude()));
        return dLat * dLat + dLon * dLon;
    }

    /**
     * @param rows         CSV 전체 행 수
     * @param targets      들여올 대상 행 수 (동반 가능한 여행·문화·카페·숙박)
     * @param duplicates   파일 안에서 같은 시설이 반복된 행 수 (건너뜀)
     * @param created      새로 만든 장소 수
     * @param updated      예전에 들여온 장소를 다시 반영한 수
     * @param matchedTourApi TourAPI 장소와 같은 곳으로 판정한 수 (새로 만들지 않음)
     * @param policyFilled 그중 비어 있던 정책 칸을 하나 이상 채운 수
     */
    public record ImportResult(int rows, int targets, int duplicates, int created, int updated,
                               int matchedTourApi, int policyFilled) {
    }
}
