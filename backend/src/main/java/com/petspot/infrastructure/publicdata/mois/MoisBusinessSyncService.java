package com.petspot.infrastructure.publicdata.mois;

import com.petspot.domain.place.entity.Place;
import com.petspot.domain.place.repository.PlaceRepository;
import lombok.extern.slf4j.Slf4j;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 행정안전부 인허가 데이터(동물병원·동물미용)를 장소로 동기화한다 (TSK-DATA-018, TSK-DATA-019, ADR-017).
 * 업종({@link MoisBusinessType})마다 따로 받고 따로 숨긴다. 한 업종이 실패해도 다른 업종에는 영향이 없다.
 *
 * <ol>
 *   <li>영업 중(상태 {@code 01})인 업소를 모두 받는다.</li>
 *   <li>좌표(EPSG:5174)가 있는 곳만 {@code mois:관리번호} 장소로 만들거나 갱신한다. 수정 시각이 같으면 좌표 변환을 건너뛴다.</li>
 *   <li>다 받았을 때만, 이번 목록에 없는 같은 업종 업소(폐업·휴업 등)를 숨긴다. 지우지 않는다(리뷰·즐겨찾기 보존, ADR-014와 같은 방식).</li>
 * </ol>
 * {@code dryRun}이면 같은 처리를 한 뒤 저장하지 않고 되돌린다.
 */
@Slf4j
@Service
public class MoisBusinessSyncService {

    public static final String ID_PREFIX = "mois:";

    private static final ZoneId KOREA = ZoneId.of("Asia/Seoul");
    private static final DateTimeFormatter MODIFIED_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final GeometryFactory GEOMETRY_FACTORY = new GeometryFactory(new PrecisionModel(), 4326);

    private final MoisApiClient client;
    private final Tm5174Converter converter;
    private final PlaceRepository placeRepository;
    private final TransactionTemplate transaction;

    public MoisBusinessSyncService(MoisApiClient client, Tm5174Converter converter,
                                         PlaceRepository placeRepository, PlatformTransactionManager transactionManager) {
        this.client = client;
        this.converter = converter;
        this.placeRepository = placeRepository;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    public SyncResult syncFromApi(MoisBusinessType type, boolean dryRun) {
        MoisApiClient.FetchResult fetched = client.fetchAllOpen(type.service());
        return apply(type, fetched.items(), fetched.complete(), dryRun);
    }

    /**
     * @param type     업종
     * @param items    영업 중인 업소 목록
     * @param complete 전체를 다 받았는지. 아니면 목록에 없는 업소를 숨기지 않는다
     */
    public SyncResult apply(MoisBusinessType type, List<MoisBusinessItem> items, boolean complete, boolean dryRun) {
        SyncResult result = transaction.execute(status -> {
            SyncResult r = process(type, items, complete);
            if (dryRun) {
                status.setRollbackOnly();
            }
            return r;
        });
        log.info("[MOIS SYNC] {} {}{}", type, dryRun ? "(dry-run, 저장 안 함) " : "", result);
        return result;
    }

    private SyncResult process(MoisBusinessType type, List<MoisBusinessItem> items, boolean complete) {
        ZonedDateTime now = ZonedDateTime.now(KOREA);
        Map<String, Place> existing = placeRepository.findAllByDataSourceAndCategory(Place.DATA_SOURCE_MOIS, type.category())
                .stream().collect(Collectors.toMap(Place::getPublicDataId, Function.identity(), (a, b) -> a));
        Set<String> seen = new HashSet<>();
        List<Place> toCreate = new ArrayList<>();
        int open = 0;
        int created = 0;
        int updated = 0;
        int unchanged = 0;
        int skipped = 0;

        for (MoisBusinessItem item : items) {
            if (!MoisBusinessItem.STATUS_OPEN.equals(item.statusCode()) || isBlank(item.managementNo())
                    || isBlank(item.name())) {
                continue;
            }
            String id = ID_PREFIX + item.managementNo().trim();
            if (!seen.add(id)) {
                continue;
            }
            open++;
            Place place = existing.get(id);
            ZonedDateTime modifiedAt = parseModified(item.modifiedAt());
            if (place != null && modifiedAt != null && place.getPublicDataModifiedAt() != null
                    && modifiedAt.isEqual(place.getPublicDataModifiedAt())) {
                place.unhide();
                unchanged++;
                continue;
            }
            String address = !isBlank(item.roadAddress()) ? item.roadAddress().trim()
                    : (!isBlank(item.lotAddress()) ? item.lotAddress().trim() : null);
            double[] latLon = converter.toLatLon(item.x(), item.y()).orElse(null);
            if (address == null || latLon == null) {
                skipped++; // 좌표·주소가 없으면 지도에 둘 수 없다 (신규 등록 직후 좌표가 빈 경우가 있음)
                continue;
            }
            Point location = GEOMETRY_FACTORY.createPoint(new Coordinate(latLon[1], latLon[0]));
            String name = item.name().trim();
            String phone = isBlank(item.phone()) ? null : item.phone().trim();
            if (place == null) {
                place = Place.builder()
                        .publicDataId(id).dataSource(Place.DATA_SOURCE_MOIS)
                        .name(name).category(type.category()).categoryName(type.categoryName()).address(address)
                        .location(location).latitude(latLon[0]).longitude(latLon[1])
                        .build();
                toCreate.add(place);
                created++;
            } else {
                updated++;
            }
            place.applyMoisInfo(type.category(), type.categoryName(), name, address, location, latLon[0], latLon[1], phone,
                    modifiedAt, now);
        }
        placeRepository.saveAll(toCreate);

        int hidden = 0;
        if (complete) {
            for (Place place : existing.values()) {
                if (!seen.contains(place.getPublicDataId()) && place.getHiddenAt() == null) {
                    place.hideFromPublicData(now);
                    hidden++;
                }
            }
        }
        return new SyncResult(items.size(), open, created, updated, unchanged, skipped, hidden, complete);
    }

    private static ZonedDateTime parseModified(String text) {
        if (isBlank(text)) {
            return null;
        }
        try {
            return LocalDateTime.parse(text.trim(), MODIFIED_FORMAT).atZone(KOREA);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    /**
     * @param fetched   받은 건수
     * @param open      영업 중인 업소 수 (중복 관리번호 제외)
     * @param created   새로 만든 장소
     * @param updated   정보가 바뀌어 갱신한 장소
     * @param unchanged 수정 시각이 같아 그대로 둔 장소
     * @param skipped   좌표·주소가 없어 넣지 못한 업소
     * @param hidden    이번 목록에 없어(폐업 등) 숨긴 장소
     * @param complete  전체를 다 받았는지 (false면 숨기지 않음)
     */
    public record SyncResult(int fetched, int open, int created, int updated, int unchanged, int skipped, int hidden,
                             boolean complete) {
    }

}
