package com.petspot.infrastructure.publicdata.mois;

import com.petspot.domain.place.entity.Place;
import com.petspot.domain.place.repository.PlaceRepository;
import com.petspot.infrastructure.publicdata.kcisa.KcisaHospitalHoursService;
import com.petspot.infrastructure.publicdata.mois.MoisBusinessSyncService.SyncResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.PrecisionModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * TSK-DATA-018·019: 행정안전부 동물병원·동물미용 동기화와 문화정보원 진료 시간 붙이기를 실제 PostGIS 테스트 DB에서 확인한다 (ADR-017).
 * 좌표 변환(ST_Transform 5174 → 4326)도 실제 DB로 한다. 다른 테스트와 섞이지 않게 서해 바다 위 좌표(34.0067N, 124.5236E)를 쓴다.
 */
@SpringBootTest
@Transactional
class MoisBusinessSyncIntegrationTest {

    /** 34.0067N, 124.5236E를 EPSG:5174로 바꾼 값 */
    private static final String X = "-28867.3226";
    private static final String Y = "59368.0148";
    private static final GeometryFactory GEOMETRY_FACTORY = new GeometryFactory(new PrecisionModel(), 4326);

    @Autowired
    private MoisBusinessSyncService syncService;
    @Autowired
    private KcisaHospitalHoursService hoursService;
    @Autowired
    private PlaceRepository placeRepository;

    private static MoisBusinessItem item(String no, String name, String status, String x, String y, String modified) {
        return new MoisBusinessItem(no, name, status, "테스트시 바다로 1", "", "061-000-0000", x, y, modified);
    }

    @Test
    @DisplayName("영업 중이고 좌표가 있는 병원만 넣고, 다시 받으면 바뀐 곳만 갱신하며, 목록에서 빠진 병원은 숨긴다. 문화정보원 진료 시간을 붙인다")
    void sync_CreateUpdateHideAndAttachHours() {
        // given: 예전에 들여왔지만 이번 목록에 없는(폐업한) 병원
        Place closed = placeRepository.save(Place.builder()
                .publicDataId("mois:test-closed").dataSource(Place.DATA_SOURCE_MOIS)
                .name("폐업 동물병원").category("HOSPITAL").categoryName("동물병원").address("테스트")
                .location(GEOMETRY_FACTORY.createPoint(new Coordinate(124.53, 34.01))).latitude(34.01).longitude(124.53)
                .build());

        List<MoisBusinessItem> items = List.of(
                item("test-1", "바다 동물병원", "01", X, Y, "2026-12-07 08:58:56"),
                item("test-2", "좌표없는 동물병원", "01", "", "", "2026-12-07 08:58:56"),
                item("test-3", "휴업 동물병원", "02", X, Y, "2026-12-07 08:58:56"));

        SyncResult first = syncService.apply(MoisBusinessType.HOSPITAL, items, true, false);
        placeRepository.flush();

        assertThat(first.open()).isEqualTo(2);
        assertThat(first.created()).isEqualTo(1);
        assertThat(first.skipped()).isEqualTo(1);
        assertThat(first.hidden()).isEqualTo(1);
        Place hospital = placeRepository.findByPublicDataId("mois:test-1").orElseThrow();
        assertThat(hospital.getDataSource()).isEqualTo(Place.DATA_SOURCE_MOIS);
        assertThat(hospital.getCategory()).isEqualTo("HOSPITAL");
        assertThat(hospital.getCategoryName()).isEqualTo("동물병원");
        assertThat(hospital.getPhone()).isEqualTo("061-000-0000");
        assertThat(hospital.getLatitude()).isCloseTo(34.0067, within(0.0001));
        assertThat(hospital.getLongitude()).isCloseTo(124.5236, within(0.0001));
        assertThat(hospital.needsTourApiDetail()).isFalse();
        assertThat(placeRepository.findById(closed.getId()).orElseThrow().getHiddenAt()).isNotNull();

        // 같은 수정 시각이면 그대로, 바뀌면 갱신
        assertThat(syncService.apply(MoisBusinessType.HOSPITAL, items, true, false).unchanged()).isEqualTo(1);
        SyncResult changed = syncService.apply(MoisBusinessType.HOSPITAL, List.of(
                item("test-1", "바다 24시 동물병원", "01", X, Y, "2026-12-08 10:00:00")), true, false);
        assertThat(changed.updated()).isEqualTo(1);
        assertThat(placeRepository.findByPublicDataId("mois:test-1").orElseThrow().getName()).isEqualTo("바다 24시 동물병원");

        // 문화정보원: 100m 떨어진 같은 이름 병원 행 → 진료 시간·홈페이지, 1km 떨어진 행은 붙이지 않음
        KcisaHospitalHoursService.Result hours = hoursService.attach(List.of(
                kcisaRow("바다24시동물병원", "34.0076", "124.5236", "매일 00:00~24:00", "연중무휴"),
                kcisaRow("바다 24시 동물병원", "34.0157", "124.5236", "월~금 09:00~18:00", "일요일")), false);
        placeRepository.flush();

        assertThat(hours.targets()).isEqualTo(2);
        assertThat(hours.matched()).isEqualTo(1);
        Place withHours = placeRepository.findByPublicDataId("mois:test-1").orElseThrow();
        assertThat(withHours.getOperatingHours()).isEqualTo("진료 시간: 매일 00:00~24:00\n쉬는 날: 연중무휴");
        assertThat(withHours.getDetailInfo()).containsEntry("homepage", "https://www.example.com");

        // 다시 동기화해도 진료 시간은 남는다
        syncService.apply(MoisBusinessType.HOSPITAL, List.of(item("test-1", "바다 24시 동물병원", "01", X, Y, "2026-12-09 10:00:00")), true, false);
        assertThat(placeRepository.findByPublicDataId("mois:test-1").orElseThrow().getOperatingHours())
                .startsWith("진료 시간:");
    }

    @Test
    @DisplayName("미용 동기화는 SALON으로 넣고, 미용 목록에 없다고 병원을 숨기지 않는다 (TSK-DATA-019)")
    void syncSalon_KeepsHospitalsSeparate() {
        syncService.apply(MoisBusinessType.HOSPITAL, List.of(
                item("test-h", "바다 동물병원", "01", X, Y, "2026-12-07 08:58:56")), true, false);

        SyncResult salon = syncService.apply(MoisBusinessType.SALON, List.of(
                item("test-s", "바다 펫미용", "01", X, Y, "2026-12-07 08:58:56")), true, false);
        placeRepository.flush();

        assertThat(salon.created()).isEqualTo(1);
        assertThat(salon.hidden()).isZero();
        Place grooming = placeRepository.findByPublicDataId("mois:test-s").orElseThrow();
        assertThat(grooming.getCategory()).isEqualTo("SALON");
        assertThat(grooming.getCategoryName()).isEqualTo("동물미용");
        assertThat(grooming.getDataSource()).isEqualTo(Place.DATA_SOURCE_MOIS);
        assertThat(placeRepository.findByPublicDataId("mois:test-h").orElseThrow().getHiddenAt()).isNull();

        // 미용실이 문을 닫으면 미용만 숨긴다
        assertThat(syncService.apply(MoisBusinessType.SALON, List.of(), true, false).hidden()).isEqualTo(1);
        placeRepository.flush();
        assertThat(placeRepository.findByPublicDataId("mois:test-s").orElseThrow().getHiddenAt()).isNotNull();
        assertThat(placeRepository.findByPublicDataId("mois:test-h").orElseThrow().getHiddenAt()).isNull();
    }

    private static Map<String, String> kcisaRow(String name, String lat, String lon, String hours, String closedDays) {
        return Map.of("시설명", name, "카테고리3", "동물병원", "위도", lat, "경도", lon,
                "운영시간", hours, "휴무일", closedDays, "홈페이지", "www.example.com");
    }
}
