package com.petspot.infrastructure.publicdata.kcisa;

import com.petspot.domain.place.entity.Place;
import com.petspot.domain.place.repository.PlaceRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * 문화정보원 CSV의 동물병원 행에서 진료 시간·쉬는 날·홈페이지를 행정안전부 동물병원 장소에 붙인다 (TSK-DATA-018, ADR-017).
 *
 * <p>문화정보원 병원은 새 장소로 만들지 않는다(영업 상태가 없고 같은 곳이 여러 행). 300m 안에서 이름이 같은(한쪽이 다른 쪽을 포함)
 * 행정안전부 병원 중 가장 가까운 곳에만 붙인다. 행정안전부 동기화는 진료 시간을 건드리지 않으므로 한 번 붙이면 유지된다.
 * 실측(2026-12-09): 영업 중 병원 5,267곳 중 3,441곳이 맞춰지고 2,662곳에 운영시간이 있다.
 */
@Slf4j
@Service
public class KcisaHospitalHoursService {

    static final String HOSPITAL_CATEGORY3 = "동물병원";
    static final String CATEGORY = "HOSPITAL";
    /** 위경도 칸 크기(약 1km). 이웃 칸까지 보면 300m 안의 병원을 모두 찾는다 */
    private static final double CELL = 0.01;

    private final PlaceRepository placeRepository;
    private final TransactionTemplate transaction;

    public KcisaHospitalHoursService(PlaceRepository placeRepository, PlatformTransactionManager transactionManager) {
        this.placeRepository = placeRepository;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    public Result attachFromFile(Path file, boolean dryRun) throws IOException {
        return attach(KcisaCsvReader.read(file), dryRun);
    }

    public Result attach(List<Map<String, String>> rows, boolean dryRun) {
        Result result = transaction.execute(status -> {
            Result r = process(rows);
            if (dryRun) {
                status.setRollbackOnly();
            }
            return r;
        });
        log.info("[KCISA HOSPITAL HOURS] {}{}", dryRun ? "(dry-run, 저장 안 함) " : "", result);
        return result;
    }

    private Result process(List<Map<String, String>> rows) {
        List<Place> hospitals = placeRepository.findAllByDataSourceAndCategory(Place.DATA_SOURCE_MOIS, CATEGORY);
        Map<Long, List<Place>> grid = new HashMap<>();
        for (Place p : hospitals) {
            grid.computeIfAbsent(cell(p.getLatitude(), p.getLongitude()), k -> new ArrayList<>()).add(p);
        }
        int targets = 0;
        int matched = 0;
        Set<Place> attached = new HashSet<>();
        for (Map<String, String> row : rows) {
            if (!HOSPITAL_CATEGORY3.equals(KcisaPetFacilityMapper.get(row, KcisaPetFacilityMapper.COL_CATEGORY3))) {
                continue;
            }
            String hours = hours(row);
            String homepage = KcisaPetFacilityMapper.normalizeUrl(
                    KcisaPetFacilityMapper.value(KcisaPetFacilityMapper.get(row, KcisaPetFacilityMapper.COL_HOMEPAGE)));
            Double lat = parse(KcisaPetFacilityMapper.get(row, KcisaPetFacilityMapper.COL_LAT));
            Double lon = parse(KcisaPetFacilityMapper.get(row, KcisaPetFacilityMapper.COL_LON));
            String name = KcisaPetFacilityMapper.get(row, KcisaPetFacilityMapper.COL_NAME);
            if ((hours == null && homepage == null) || lat == null || lon == null || name.isEmpty()) {
                continue;
            }
            targets++;
            Optional<Place> same = findSame(grid, name, lat, lon);
            if (same.isEmpty()) {
                continue;
            }
            matched++;
            same.get().applyKcisaHospitalHours(hours, homepage);
            attached.add(same.get());
        }
        return new Result(hospitals.size(), targets, matched, attached.size());
    }

    /** 진료 시간·쉬는 날을 다른 장소와 같은 여러 줄 형식으로 */
    static String hours(Map<String, String> row) {
        List<String> lines = new ArrayList<>();
        String h = KcisaPetFacilityMapper.value(KcisaPetFacilityMapper.get(row, KcisaPetFacilityMapper.COL_HOURS));
        if (h != null) {
            lines.add("진료 시간: " + h);
        }
        String c = KcisaPetFacilityMapper.value(KcisaPetFacilityMapper.get(row, KcisaPetFacilityMapper.COL_CLOSED_DAYS));
        if (c != null) {
            lines.add("쉬는 날: " + c);
        }
        return lines.isEmpty() ? null : String.join("\n", lines);
    }

    private static Optional<Place> findSame(Map<Long, List<Place>> grid, String name, double lat, double lon) {
        String normalized = KcisaPetFacilityImportService.normalizeName(name);
        List<Place> candidates = new ArrayList<>();
        long latCell = (long) Math.floor(lat / CELL);
        long lonCell = (long) Math.floor(lon / CELL);
        for (long dy = -1; dy <= 1; dy++) {
            for (long dx = -1; dx <= 1; dx++) {
                candidates.addAll(grid.getOrDefault(key(latCell + dy, lonCell + dx), List.of()));
            }
        }
        return candidates.stream()
                .filter(p -> meters(p, lat, lon) <= KcisaPetFacilityImportService.MATCH_DISTANCE_METERS)
                .filter(p -> KcisaPetFacilityImportService.isSameName(normalized,
                        KcisaPetFacilityImportService.normalizeName(p.getName())))
                .min(Comparator.comparingDouble(p -> meters(p, lat, lon)));
    }

    private static long cell(double lat, double lon) {
        return key((long) Math.floor(lat / CELL), (long) Math.floor(lon / CELL));
    }

    private static long key(long latCell, long lonCell) {
        return latCell * 1_000_000L + lonCell;
    }

    /** 가까운 거리용 근사(평면) */
    private static double meters(Place p, double lat, double lon) {
        double dLat = (p.getLatitude() - lat) * 111_320.0;
        double dLon = (p.getLongitude() - lon) * 111_320.0 * Math.cos(Math.toRadians(lat));
        return Math.sqrt(dLat * dLat + dLon * dLon);
    }

    private static Double parse(String text) {
        try {
            return text.isEmpty() ? null : Double.valueOf(text);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * @param hospitals 행정안전부 병원 장소 수
     * @param targets   진료 시간이나 홈페이지가 있는 문화정보원 병원 행 수
     * @param matched   그중 행정안전부 병원과 맞춰진 행 수
     * @param attached  정보를 붙인 병원 장소 수 (여러 행이 같은 병원에 맞춰지면 한 번)
     */
    public record Result(int hospitals, int targets, int matched, int attached) {
    }
}
