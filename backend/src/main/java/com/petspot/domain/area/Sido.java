package com.petspot.domain.area;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * 시도 (TSK-BE-051, ADR-022). 주소 맨 앞 낱말을 지금 이름으로 모은다 — 옛 이름(강원도·전라북도)과 줄임말(서울·경기)도 같은 곳.
 * 광주광역시·전라남도는 전남광주통합특별시로 합쳐졌다(장소 주소 대부분이 새 이름). slug는 바꾸지 않는다(바꾸면 301).
 */
public enum Sido {
    SEOUL("seoul", "서울특별시", "서울", List.of("서울")),
    BUSAN("busan", "부산광역시", "부산", List.of("부산")),
    DAEGU("daegu", "대구광역시", "대구", List.of("대구")),
    INCHEON("incheon", "인천광역시", "인천", List.of("인천")),
    DAEJEON("daejeon", "대전광역시", "대전", List.of("대전")),
    ULSAN("ulsan", "울산광역시", "울산", List.of("울산")),
    SEJONG("sejong", "세종특별자치시", "세종", List.of("세종", "세종시")),
    GYEONGGI("gyeonggi", "경기도", "경기", List.of("경기")),
    GANGWON("gangwon", "강원특별자치도", "강원", List.of("강원도", "강원")),
    CHUNGBUK("chungbuk", "충청북도", "충북", List.of("충북")),
    CHUNGNAM("chungnam", "충청남도", "충남", List.of("충남")),
    JEONBUK("jeonbuk", "전북특별자치도", "전북", List.of("전라북도", "전북")),
    JEONNAM_GWANGJU("jeonnam-gwangju", "전남광주통합특별시", "전남광주", List.of("전라남도", "전남", "광주광역시", "광주")),
    GYEONGBUK("gyeongbuk", "경상북도", "경북", List.of("경북")),
    GYEONGNAM("gyeongnam", "경상남도", "경남", List.of("경남")),
    JEJU("jeju", "제주특별자치도", "제주", List.of("제주도", "제주"));

    private final String slug;
    private final String officialName;
    private final String shortName;
    private final List<String> aliases;

    Sido(String slug, String officialName, String shortName, List<String> aliases) {
        this.slug = slug;
        this.officialName = officialName;
        this.shortName = shortName;
        this.aliases = aliases;
    }

    public String slug() {
        return slug;
    }

    public String officialName() {
        return officialName;
    }

    public String shortName() {
        return shortName;
    }

    /** 주소 맨 앞 낱말 → 시도 */
    public static Optional<Sido> fromAddressToken(String token) {
        if (token == null) {
            return Optional.empty();
        }
        return Arrays.stream(values())
                .filter(s -> s.officialName.equals(token) || s.aliases.contains(token))
                .findFirst();
    }

    public static Optional<Sido> fromSlug(String slug) {
        return Arrays.stream(values()).filter(s -> s.slug.equals(slug)).findFirst();
    }
}
