package com.petspot.domain.area;

import java.util.Optional;
import java.util.regex.Pattern;

/**
 * 주소 → 시도·시군구 (TSK-BE-051). "경기도 수원시 영통구 …"는 수원시까지, 세종처럼 시군구가 없거나 둘째 낱말이 도로명이면 시도만.
 */
public record AreaAddress(Sido sido, String sigungu) {

    private static final Pattern SIGUNGU = Pattern.compile("^[가-힣]{1,6}(시|군|구)$");

    public static Optional<AreaAddress> parse(String address) {
        if (address == null || address.isBlank()) {
            return Optional.empty();
        }
        String[] tokens = address.trim().split("\\s+");
        return Sido.fromAddressToken(tokens[0]).map(sido -> {
            String sigungu = null;
            if (sido != Sido.SEJONG && tokens.length > 1 && SIGUNGU.matcher(tokens[1]).matches()) {
                sigungu = tokens[1];
            }
            return new AreaAddress(sido, sigungu);
        });
    }

    /** 화면 이름: "서울 강남구", 합쳐진 전남광주의 옛 광주 구는 "광주 서구" */
    public static String label(Sido sido, String sigungu) {
        if (sigungu == null) {
            return sido.shortName();
        }
        String prefix = sido == Sido.JEONNAM_GWANGJU && sigungu.endsWith("구") ? "광주" : sido.shortName();
        return prefix + " " + sigungu;
    }
}
