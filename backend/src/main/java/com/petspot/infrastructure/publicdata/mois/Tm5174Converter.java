package com.petspot.infrastructure.publicdata.mois;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * 행정안전부 인허가 좌표(EPSG:5174, 보정계수 없는 Bessel 중부원점 TM)를 위경도(WGS84)로 바꾼다 (TSK-DATA-018).
 *
 * <p>PostGIS {@code ST_Transform}을 쓴다. 우리 DB(PostGIS 3.5, PROJ 7.2)는 측지계 변환까지 해 준다 - Bessel 타원체만 바꾼 값과
 * 약 300m 차이, 문화정보원 같은 이름 병원과의 거리 중앙값 3.4m (2026-12-09, DATA_SOURCES 5장). 라이브러리를 늘리지 않으려고 DB에 맡긴다.
 */
@Component
@RequiredArgsConstructor
public class Tm5174Converter {

    /** 국내로 볼 위경도 범위 (변환 결과가 이 밖이면 좌표 오류로 본다) */
    private static final double MIN_LAT = 33.0;
    private static final double MAX_LAT = 39.0;
    private static final double MIN_LON = 124.0;
    private static final double MAX_LON = 132.0;

    private final JdbcTemplate jdbcTemplate;

    /** @return [위도, 경도]. 값이 없거나 숫자가 아니거나 국내 범위 밖이면 비어 있음 */
    public Optional<double[]> toLatLon(String x, String y) {
        Double tx = parse(x);
        Double ty = parse(y);
        if (tx == null || ty == null || tx == 0 || ty == 0) {
            return Optional.empty();
        }
        double[] latLon = jdbcTemplate.queryForObject(
                "select ST_Y(g), ST_X(g) from (select ST_Transform(ST_SetSRID(ST_MakePoint(?, ?), 5174), 4326) g) t",
                (rs, i) -> new double[]{rs.getDouble(1), rs.getDouble(2)}, tx, ty);
        if (latLon == null || latLon[0] < MIN_LAT || latLon[0] > MAX_LAT || latLon[1] < MIN_LON || latLon[1] > MAX_LON) {
            return Optional.empty();
        }
        return Optional.of(latLon);
    }

    private static Double parse(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return Double.valueOf(text.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
