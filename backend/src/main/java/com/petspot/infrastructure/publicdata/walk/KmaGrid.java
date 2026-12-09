package com.petspot.infrastructure.publicdata.walk;

/**
 * 기상청 동네예보 격자 좌표 (TSK-BE-042). 위경도를 기상청 공개 변환식(Lambert 정각원추, 5km 격자)으로 바꾼다.
 * 서울시청(37.5665, 126.9780)은 (60, 127).
 */
public record KmaGrid(int nx, int ny) {

    private static final double EARTH_RADIUS_KM = 6371.00877;
    private static final double GRID_KM = 5.0;
    private static final double STANDARD_LAT1 = 30.0;
    private static final double STANDARD_LAT2 = 60.0;
    private static final double ORIGIN_LON = 126.0;
    private static final double ORIGIN_LAT = 38.0;
    private static final double ORIGIN_X = 43;
    private static final double ORIGIN_Y = 136;

    public static KmaGrid from(double latitude, double longitude) {
        double degToRad = Math.PI / 180.0;
        double re = EARTH_RADIUS_KM / GRID_KM;
        double slat1 = STANDARD_LAT1 * degToRad;
        double slat2 = STANDARD_LAT2 * degToRad;
        double olon = ORIGIN_LON * degToRad;
        double olat = ORIGIN_LAT * degToRad;

        double sn = Math.tan(Math.PI * 0.25 + slat2 * 0.5) / Math.tan(Math.PI * 0.25 + slat1 * 0.5);
        sn = Math.log(Math.cos(slat1) / Math.cos(slat2)) / Math.log(sn);
        double sf = Math.tan(Math.PI * 0.25 + slat1 * 0.5);
        sf = Math.pow(sf, sn) * Math.cos(slat1) / sn;
        double ro = Math.tan(Math.PI * 0.25 + olat * 0.5);
        ro = re * sf / Math.pow(ro, sn);

        double ra = Math.tan(Math.PI * 0.25 + latitude * degToRad * 0.5);
        ra = re * sf / Math.pow(ra, sn);
        double theta = longitude * degToRad - olon;
        if (theta > Math.PI) {
            theta -= 2.0 * Math.PI;
        }
        if (theta < -Math.PI) {
            theta += 2.0 * Math.PI;
        }
        theta *= sn;

        int nx = (int) Math.floor(ra * Math.sin(theta) + ORIGIN_X + 0.5);
        int ny = (int) Math.floor(ro - ra * Math.cos(theta) + ORIGIN_Y + 0.5);
        return new KmaGrid(nx, ny);
    }
}
