package com.petspot.domain.walk;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 산책 지수 계산 (TSK-BE-042). 100점에서 날씨·미세먼지 항목마다 감점하고, 감점 이유를 큰 것부터 문구로 돌려준다.
 * 값이 없는 항목(한쪽 API 실패 등)은 감점하지 않는다.
 *
 * <table>
 *   <tr><th>항목</th><th>감점</th></tr>
 *   <tr><td>기온</td><td>33℃ 이상 -60, 30~33 -40, 27~30 -20 / 0~5 -5, -5~0 -15, -10~-5 -30, -10 미만 -50</td></tr>
 *   <tr><td>강수</td><td>비·눈(형태 1·2·3) 1시간 1mm 미만 -30, 1~5mm -50, 5mm 이상 -60. 빗방울·눈날림(5·6·7) -20</td></tr>
 *   <tr><td>바람</td><td>9m/s 이상 -15, 14m/s 이상 -35</td></tr>
 *   <tr><td>미세먼지</td><td>PM10·PM2.5 중 나쁜 등급: 보통 -5, 나쁨 -35, 매우 나쁨 -60</td></tr>
 * </table>
 * 점수: 80 이상 좋음, 60 이상 보통, 40 이상 나쁨, 그 아래 매우 나쁨.
 */
public final class WalkIndexCalculator {

    private WalkIndexCalculator() {
    }

    public static Result calculate(Conditions c) {
        List<Penalty> penalties = new ArrayList<>();
        temperature(c.temperature(), penalties);
        precipitation(c.precipitationType(), c.rainfallMm(), penalties);
        wind(c.windSpeed(), penalties);
        air(c.airGrade(), penalties);

        int score = 100 - penalties.stream().mapToInt(Penalty::points).sum();
        score = Math.max(0, Math.min(100, score));
        List<String> reasons = penalties.stream()
                .filter(p -> p.reason() != null)
                .sorted(Comparator.comparingInt(Penalty::points).reversed())
                .map(Penalty::reason)
                .toList();
        return new Result(score, WalkGrade.fromScore(score), reasons);
    }

    private static void temperature(Double t, List<Penalty> penalties) {
        if (t == null) {
            return;
        }
        if (t >= 33) {
            penalties.add(new Penalty(60, "폭염이에요. 뜨거운 바닥에 발바닥을 데일 수 있어요."));
        } else if (t >= 30) {
            penalties.add(new Penalty(40, "더워요. 해가 진 뒤 그늘 위주로 짧게 걸어요."));
        } else if (t >= 27) {
            penalties.add(new Penalty(20, "조금 더워요. 물을 꼭 챙겨요."));
        } else if (t < -10) {
            penalties.add(new Penalty(50, "한파예요. 밖에 오래 있지 않아요."));
        } else if (t < -5) {
            penalties.add(new Penalty(30, "많이 추워요. 옷을 입히고 짧게 걸어요."));
        } else if (t < 0) {
            penalties.add(new Penalty(15, "추워요. 털이 짧은 친구는 옷을 입혀요."));
        } else if (t < 5) {
            penalties.add(new Penalty(5, "쌀쌀해요. 체온을 잘 지켜 줘요."));
        }
    }

    private static void precipitation(Integer type, Double rainfallMm, List<Penalty> penalties) {
        if (type == null || type == 0) {
            return;
        }
        switch (type) {
            case 1, 2, 3 -> {
                String what = type == 1 ? "비가" : type == 3 ? "눈이" : "비나 눈이";
                if (rainfallMm != null && rainfallMm >= 5) {
                    penalties.add(new Penalty(60, what + " 많이 와요."));
                } else if (rainfallMm != null && rainfallMm < 1) {
                    // 2026-12-09 서울 0.1mm처럼 가늘게 오는 비까지 "나쁨"으로 보지 않는다
                    penalties.add(new Penalty(30, what + " 조금 와요. 우비를 챙겨요."));
                } else {
                    penalties.add(new Penalty(50, what + " 와요."));
                }
            }
            case 5 -> penalties.add(new Penalty(20, "빗방울이 떨어져요."));
            case 6, 7 -> penalties.add(new Penalty(20, "눈이 날려요."));
            default -> {
                // 알 수 없는 강수 형태는 감점하지 않는다
            }
        }
    }

    private static void wind(Double speed, List<Penalty> penalties) {
        if (speed == null) {
            return;
        }
        if (speed >= 14) {
            penalties.add(new Penalty(35, "바람이 아주 강해요."));
        } else if (speed >= 9) {
            penalties.add(new Penalty(15, "바람이 강해요."));
        }
    }

    private static void air(Integer grade, List<Penalty> penalties) {
        if (grade == null) {
            return;
        }
        switch (grade) {
            case AirGrade.NORMAL -> penalties.add(new Penalty(5, null));
            case AirGrade.BAD -> penalties.add(new Penalty(35, "미세먼지가 나빠요. 짧게 걷고 와요."));
            case AirGrade.VERY_BAD -> penalties.add(new Penalty(60, "미세먼지가 매우 나빠요."));
            default -> {
                // 좋음
            }
        }
    }

    /** 감점 하나. reason이 null이면 문구 없이 점수만 뺀다(미세먼지 보통) */
    private record Penalty(int points, String reason) {
    }

    /**
     * @param precipitationType 기상청 강수 형태(0 없음, 1 비, 2 비/눈, 3 눈, 5 빗방울, 6 빗방울눈날림, 7 눈날림)
     * @param airGrade          미세먼지 등급 1~4 ({@link AirGrade})
     */
    public record Conditions(Double temperature, Integer precipitationType, Double rainfallMm, Double windSpeed,
                             Integer airGrade) {
    }

    public record Result(int score, WalkGrade grade, List<String> reasons) {
    }
}
