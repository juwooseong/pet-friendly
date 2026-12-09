package com.petspot.domain.walk;

/**
 * 미세먼지 등급 1~4 (좋음·보통·나쁨·매우 나쁨). 에어코리아가 준 등급을 먼저 쓰고,
 * 등급이 비어 있으면 환경부 예보 기준으로 값에서 계산한다 (TSK-BE-042).
 * <ul>
 *   <li>PM10: 0~30 좋음, 31~80 보통, 81~150 나쁨, 151~ 매우 나쁨</li>
 *   <li>PM2.5: 0~15 좋음, 16~35 보통, 36~75 나쁨, 76~ 매우 나쁨</li>
 * </ul>
 */
public final class AirGrade {

    public static final int GOOD = 1;
    public static final int NORMAL = 2;
    public static final int BAD = 3;
    public static final int VERY_BAD = 4;

    private AirGrade() {
    }

    public static Integer pm10(Integer grade, Integer value) {
        if (isValid(grade)) {
            return grade;
        }
        if (value == null) {
            return null;
        }
        return value <= 30 ? GOOD : value <= 80 ? NORMAL : value <= 150 ? BAD : VERY_BAD;
    }

    public static Integer pm25(Integer grade, Integer value) {
        if (isValid(grade)) {
            return grade;
        }
        if (value == null) {
            return null;
        }
        return value <= 15 ? GOOD : value <= 35 ? NORMAL : value <= 75 ? BAD : VERY_BAD;
    }

    /** 둘 중 나쁜 쪽. 둘 다 없으면 null */
    public static Integer worse(Integer a, Integer b) {
        if (a == null) {
            return b;
        }
        if (b == null) {
            return a;
        }
        return Math.max(a, b);
    }

    public static String label(Integer grade) {
        if (grade == null) {
            return null;
        }
        return switch (grade) {
            case GOOD -> "좋음";
            case NORMAL -> "보통";
            case BAD -> "나쁨";
            default -> "매우 나쁨";
        };
    }

    private static boolean isValid(Integer grade) {
        return grade != null && grade >= GOOD && grade <= VERY_BAD;
    }
}
