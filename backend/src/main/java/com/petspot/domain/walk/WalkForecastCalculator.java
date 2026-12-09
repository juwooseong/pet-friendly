package com.petspot.domain.walk;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 하루 산책 예보 (TSK-BE-043). 시간마다 {@link WalkIndexCalculator}로 점수를 내고 하루로 묶는다.
 * <ul>
 *   <li>하루 점수: 산책하는 시간(07~21시) 점수의 평균. 그 시간 예보가 없으면 있는 시간 전체의 평균.</li>
 *   <li>좋은 시간: 고를 수 있는 시간(오늘은 지금 이후) 중 이어진 두 시간의 점수 합이 가장 큰 곳, 같으면 이른 쪽.</li>
 *   <li>이유: 산책하는 시간에 가장 자주 나온 감점 이유 두 개.</li>
 *   <li>준비물: 비·눈·추위·더위·미세먼지에 따라 정해진 것 (최대 3개).</li>
 * </ul>
 * 소나기(강수 형태 4)는 비(1)로 계산한다. 미세먼지는 그날 예보 등급을 모든 시간에 쓴다.
 */
public final class WalkForecastCalculator {

    public static final int WALK_START_HOUR = 7;
    public static final int WALK_END_HOUR = 21;
    private static final int MAX_REASONS = 2;
    private static final int MAX_PREP = 3;

    private WalkForecastCalculator() {
    }

    /**
     * @param hours         그날의 시간별 예보 (시각 순서)
     * @param airGrade      그날 미세먼지 예보 등급 1~4, 없으면 null
     * @param firstPickable 좋은 시간으로 고를 수 있는 가장 이른 시각 (오늘이면 지금 시각, 다른 날이면 0)
     * @return 시간 예보가 하나도 없으면 null
     */
    public static Day calculate(List<Hour> hours, Integer airGrade, int firstPickable) {
        if (hours == null || hours.isEmpty()) {
            return null;
        }
        List<ScoredHour> scored = hours.stream()
                .map(h -> new ScoredHour(h, WalkIndexCalculator.calculate(new WalkIndexCalculator.Conditions(
                        h.temperature(), forCalculator(h.precipitationType()), h.rainfallMm(), h.windSpeed(), airGrade))))
                .toList();
        List<ScoredHour> walking = scored.stream().filter(s -> isWalkingHour(s.hour().hour())).toList();
        List<ScoredHour> base = walking.isEmpty() ? scored : walking;

        int score = (int) Math.round(base.stream().mapToInt(s -> s.result().score()).average().orElse(0));
        WalkGrade grade = WalkGrade.fromScore(score);

        return new Day(score, grade, reasons(base), best(base, firstPickable), prep(base, airGrade),
                scored.stream().map(s -> new HourScore(s.hour().hour(), s.result().score(), s.result().grade())).toList());
    }

    static boolean isWalkingHour(int hour) {
        return hour >= WALK_START_HOUR && hour <= WALK_END_HOUR;
    }

    /** 소나기(4)는 비(1)로 본다 */
    private static Integer forCalculator(Integer precipitationType) {
        return precipitationType != null && precipitationType == 4 ? 1 : precipitationType;
    }

    private static List<String> reasons(List<ScoredHour> hours) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (ScoredHour s : hours) {
            for (String reason : s.result().reasons()) {
                counts.merge(reason, 1, Integer::sum);
            }
        }
        return counts.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(MAX_REASONS)
                .map(Map.Entry::getKey)
                .toList();
    }

    private static BestTime best(List<ScoredHour> hours, int firstPickable) {
        List<ScoredHour> pickable = hours.stream().filter(s -> s.hour().hour() >= firstPickable).toList();
        if (pickable.isEmpty()) {
            return null;
        }
        BestTime best = null;
        int bestSum = Integer.MIN_VALUE;
        for (int i = 0; i < pickable.size(); i++) {
            ScoredHour first = pickable.get(i);
            boolean hasNext = i + 1 < pickable.size() && pickable.get(i + 1).hour().hour() == first.hour().hour() + 1;
            // 두 시간이 이어지지 않으면 한 시간짜리로 비교한다 (평균이 같도록 두 배)
            int sum = hasNext ? first.result().score() + pickable.get(i + 1).result().score() : first.result().score() * 2;
            if (sum > bestSum) {
                bestSum = sum;
                int end = (hasNext ? pickable.get(i + 1).hour().hour() : first.hour().hour()) + 1;
                best = new BestTime(first.hour().hour(), end, WalkGrade.fromScore(Math.round(sum / 2f)));
            }
        }
        return best;
    }

    private static List<String> prep(List<ScoredHour> hours, Integer airGrade) {
        Set<String> prep = new LinkedHashSet<>();
        boolean rain = hours.stream().map(s -> s.hour().precipitationType()).filter(Objects::nonNull)
                .anyMatch(t -> t == 1 || t == 2 || t == 4 || t == 5)
                || hours.stream().map(s -> s.hour().precipitationProbability()).filter(Objects::nonNull).anyMatch(p -> p >= 60);
        boolean snow = hours.stream().map(s -> s.hour().precipitationType()).filter(Objects::nonNull)
                .anyMatch(t -> t == 2 || t == 3 || t == 6 || t == 7);
        double min = hours.stream().map(s -> s.hour().temperature()).filter(Objects::nonNull)
                .mapToDouble(Double::doubleValue).min().orElse(10);
        double max = hours.stream().map(s -> s.hour().temperature()).filter(Objects::nonNull)
                .mapToDouble(Double::doubleValue).max().orElse(10);

        if (airGrade != null && airGrade >= 3) {
            prep.add("짧게 다녀오기");
            prep.add("다녀와서 털 빗기");
        }
        if (rain) {
            prep.add("우비");
            prep.add("발 닦을 수건");
        }
        if (snow || min < -10) {
            prep.add("발 보호 신발");
        }
        if (min < -5) {
            prep.add("두꺼운 옷");
        } else if (min < 3) {
            prep.add("따뜻한 옷");
        }
        if (max >= 27) {
            prep.add("물");
            prep.add("그늘 위주로 걷기");
        }
        if (prep.isEmpty()) {
            prep.add("물");
            prep.add("배변 봉투");
        }
        return new ArrayList<>(prep).subList(0, Math.min(MAX_PREP, prep.size()));
    }

    /**
     * 한 시간 예보.
     *
     * @param precipitationType 0 없음, 1 비, 2 비/눈, 3 눈, 4 소나기
     */
    public record Hour(int hour, Double temperature, Integer precipitationType, Integer precipitationProbability,
                       Double rainfallMm, Double windSpeed) {
    }

    public record HourScore(int hour, int score, WalkGrade grade) {
    }

    /** 좋은 시간: start시부터 end시 전까지 */
    public record BestTime(int start, int end, WalkGrade grade) {
    }

    public record Day(int score, WalkGrade grade, List<String> reasons, BestTime best, List<String> prep,
                      List<HourScore> hours) {
    }

    private record ScoredHour(Hour hour, WalkIndexCalculator.Result result) {
    }
}
