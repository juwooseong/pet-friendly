package com.petspot.infrastructure.publicdata.walk;

import java.util.Set;

/**
 * 측정소 주소 → 에어코리아 미세먼지 예보 권역 (TSK-BE-043). 예보는 19개 권역으로 온다:
 * 서울·부산·대구·인천·광주·대전·울산·세종·제주, 경기남부·경기북부, 영동·영서(강원), 충북·충남·전북·전남·경북·경남.
 *
 * <p>2026-12-09 측정소 목록의 주소 첫 낱말: "서울"·"서울특별시"·"경기"·"경기도"·"강원특별자치도"·"전북특별자치도"·
 * "전남광주통합특별시"(광주 구와 전남 시군이 함께) 등. 경기는 북부 10개 시군, 강원은 동해안 7개 시군을 나눈다.
 */
public final class AirForecastRegion {

    private static final Set<String> GYEONGGI_NORTH = Set.of(
            "고양시", "파주시", "의정부시", "양주시", "동두천시", "포천시", "연천군", "가평군", "남양주시", "구리시");
    private static final Set<String> GANGWON_EAST = Set.of(
            "강릉시", "동해시", "삼척시", "속초시", "고성군", "양양군", "태백시");
    private static final Set<String> GWANGJU_DISTRICTS = Set.of("동구", "서구", "남구", "북구", "광산구");

    private AirForecastRegion() {
    }

    /** 알 수 없는 주소면 null */
    public static String of(String address) {
        if (address == null || address.isBlank()) {
            return null;
        }
        String[] words = address.trim().split("\\s+");
        String first = words[0];
        String second = words.length > 1 ? words[1] : "";

        if (first.startsWith("전남광주")) {
            return GWANGJU_DISTRICTS.contains(second) ? "광주" : "전남";
        }
        if (first.startsWith("경기")) {
            return GYEONGGI_NORTH.contains(second) ? "경기북부" : "경기남부";
        }
        if (first.startsWith("강원")) {
            return GANGWON_EAST.contains(second) ? "영동" : "영서";
        }
        for (String city : new String[]{"서울", "부산", "대구", "인천", "광주", "대전", "울산", "세종", "제주"}) {
            if (first.startsWith(city)) {
                return city;
            }
        }
        if (first.startsWith("충청북") || first.startsWith("충북")) {
            return "충북";
        }
        if (first.startsWith("충청남") || first.startsWith("충남")) {
            return "충남";
        }
        if (first.startsWith("전라북") || first.startsWith("전북")) {
            return "전북";
        }
        if (first.startsWith("전라남") || first.startsWith("전남")) {
            return "전남";
        }
        if (first.startsWith("경상북") || first.startsWith("경북")) {
            return "경북";
        }
        if (first.startsWith("경상남") || first.startsWith("경남")) {
            return "경남";
        }
        return null;
    }
}
