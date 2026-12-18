package com.petspot.domain.recommend;

import com.petspot.domain.pet.entity.PetSizeCategory;
import com.petspot.domain.place.dto.PlaceFreshness;
import com.petspot.domain.place.dto.PlaceSearchResponseDto;

import java.math.BigDecimal;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 맞춤 추천 점수 (TSK-BE-050, ROADMAP v2.1.0 "맞춤 추천 설계", ADR-020). DB·외부 API 없이 후보와 상황만으로 계산한다.
 *
 * <p>100점: 크기 확인 25 · 거리 25 · 날씨 20 · 최신성 10 · 평점 5 + 방문 기록 5 · 즐겨찾기 유형 10.
 * 크기·체중이 맞지 않는 곳은 후보 쿼리에서 이미 빠졌고, 크기 정보가 없는 곳은 크기 점수 0 + {@link RecommendReason#SIZE_UNKNOWN}.
 * <p>이유 코드는 근거가 확인된 것만 준다: 실내 정보가 없는데 유형으로 실내를 짐작한 점수, 1년 안 공식 기준일, 평점은
 * 점수에만 넣고 이유 코드는 붙이지 않는다(화면이 "비 오는 날 실내"처럼 단정하지 않게).
 */
public final class RecommendationScorer {

    public static final int RESULT_LIMIT = 10;
    public static final int PER_CATEGORY_LIMIT = 4;
    /** 쇼핑은 동반 장소의 대부분(문화정보원 체인 매장)이라 2곳까지 — 나들이 추천이 매장으로 채워지지 않게 (2026-12-18) */
    public static final int SHOPPING_LIMIT = 2;

    static final int SIZE_POINTS = 25;
    static final int DISTANCE_POINTS = 25;
    static final int WEATHER_POINTS = 20;
    static final int WEATHER_GUESS_POINTS = 10;
    static final int GOOD_WALK_POINTS = 10;
    static final int FRESH_POINTS = 10;
    static final int RATING_POINTS = 5;
    static final int VISITED_POINTS = 5;
    static final int LIKE_TYPE_POINTS = 10;

    /** "가까운 곳" 묶음 거리 */
    static final double NEAR_KM = 1.0;
    /** "최근에 확인된 곳": 방문자가 이 날수 안에 확인 */
    static final int RECENT_VISITOR_DAYS = 30;
    static final BigDecimal GOOD_RATING = new BigDecimal("4.0");

    /** 실내 정보가 없을 때 실내일 가능성이 큰 유형 */
    private static final Set<String> INDOOR_LIKELY = Set.of("CAFE", "CULTURE", "HOTEL", "SHOPPING");
    private static final Set<String> BAD_WEATHER = Set.of("BAD", "VERY_BAD");
    private static final String GOOD_WEATHER = "GOOD";
    private static final String PARK = "PARK";

    private RecommendationScorer() {
    }

    /**
     * @param petSize          대표 반려동물 크기. null이면(로그인 전·반려동물 없음) 크기 점수·이유를 쓰지 않는다
     * @param weatherGrade     오늘 산책 예보 등급 GOOD·NORMAL·BAD·VERY_BAD, 모르면 null
     * @param favoriteCategory 즐겨찾기가 가장 많은 유형, 없으면 null
     * @param radiusKm         후보를 찾은 반경 (거리 점수가 반경 끝에서 0)
     */
    public record Context(PetSizeCategory petSize, String weatherGrade, String favoriteCategory, double radiusKm,
                          ZonedDateTime now) {
    }

    /** @param visited 같이 다녀왔어요 기록이 있음(반려동물이 있으면 그 크기의 기록) */
    public record Candidate(PlaceSearchResponseDto place, boolean visited) {
    }

    public record Scored(PlaceSearchResponseDto place, int score, List<RecommendReason> reasons, RecommendGroup group) {
    }

    /** 점수 높은 순(같으면 가까운 순, id 순)으로 최대 10곳, 같은 유형은 4곳까지(쇼핑은 2곳) */
    public static List<Scored> pick(List<Candidate> candidates, Context context) {
        List<Scored> scored = candidates.stream().map(c -> score(c, context))
                .sorted(Comparator.comparingInt(Scored::score).reversed()
                        .thenComparing(s -> distanceOf(s.place()))
                        .thenComparing(s -> s.place().getId()))
                .toList();
        Map<String, Integer> perCategory = new HashMap<>();
        List<Scored> picked = new ArrayList<>();
        for (Scored s : scored) {
            if (picked.size() >= RESULT_LIMIT) {
                break;
            }
            int used = perCategory.getOrDefault(s.place().getCategory(), 0);
            int limit = "SHOPPING".equals(s.place().getCategory()) ? SHOPPING_LIMIT : PER_CATEGORY_LIMIT;
            if (used >= limit) {
                continue;
            }
            perCategory.put(s.place().getCategory(), used + 1);
            picked.add(s);
        }
        return picked;
    }

    static Scored score(Candidate candidate, Context context) {
        PlaceSearchResponseDto place = candidate.place();
        List<Point> points = new ArrayList<>();
        int score = 0;

        // 크기 (반려동물이 있을 때만). 맞지 않는 크기는 후보에서 이미 빠짐
        boolean sizeUnknown = false;
        if (context.petSize() != null) {
            if (place.getAllowedSizes() != null && place.getAllowedSizes().contains(context.petSize().name())) {
                points.add(new Point(RecommendReason.SIZE_OK, SIZE_POINTS));
            } else {
                sizeUnknown = true;
                points.add(new Point(RecommendReason.SIZE_UNKNOWN, 0));
            }
        }

        // 거리: 0km 25점 → 반경 끝 0점
        double distance = distanceOf(place);
        int distancePoints = (int) Math.round(DISTANCE_POINTS * Math.max(0, 1 - distance / context.radiusKm()));
        points.add(new Point(RecommendReason.NEAR, distancePoints));

        // 날씨
        String weather = context.weatherGrade();
        if (weather != null && BAD_WEATHER.contains(weather)) {
            if (Boolean.TRUE.equals(place.getIsIndoorAllowed())) {
                points.add(new Point(RecommendReason.RAINY_INDOOR, WEATHER_POINTS));
            } else if (place.getIsIndoorAllowed() == null && INDOOR_LIKELY.contains(place.getCategory())) {
                score += WEATHER_GUESS_POINTS; // 짐작이라 이유 코드는 붙이지 않는다
            }
        } else if (GOOD_WEATHER.equals(weather) && PARK.equals(place.getCategory())) {
            points.add(new Point(RecommendReason.GOOD_WALK, GOOD_WALK_POINTS));
        }

        // 최신성: 방문자가 30일 안에 확인했으면 이유 코드, 1년 안 확인이면 점수만
        ZonedDateTime checkedAt = place.getLastCheckedAt();
        boolean recentVisitor = checkedAt != null && PlaceFreshness.VISITOR.equals(place.getLastCheckedBy())
                && checkedAt.isAfter(context.now().minusDays(RECENT_VISITOR_DAYS));
        if (recentVisitor) {
            points.add(new Point(RecommendReason.FRESH, FRESH_POINTS));
        } else if (checkedAt != null && !PlaceFreshness.isStale(checkedAt, context.now())) {
            score += FRESH_POINTS;
        }

        // 평점(점수만)·방문 기록
        if (place.getRating() != null && place.getReviewCount() != null && place.getReviewCount() > 0
                && place.getRating().compareTo(GOOD_RATING) >= 0) {
            score += RATING_POINTS;
        }
        if (candidate.visited()) {
            points.add(new Point(RecommendReason.VISITED, VISITED_POINTS));
        }

        // 즐겨찾기 유형
        if (context.favoriteCategory() != null && context.favoriteCategory().equals(place.getCategory())) {
            points.add(new Point(RecommendReason.LIKE_TYPE, LIKE_TYPE_POINTS));
        }

        score += points.stream().mapToInt(Point::points).sum();
        // 이유는 점수 큰 순. 크기 정보 없음은 0점이지만 꼭 알려야 해서 맨 앞
        List<RecommendReason> reasons = points.stream()
                .sorted(Comparator.comparing((Point p) -> p.reason() != RecommendReason.SIZE_UNKNOWN)
                        .thenComparing(Comparator.comparingInt(Point::points).reversed()))
                .map(Point::reason)
                .toList();
        return new Scored(place, score, reasons, groupOf(reasons, sizeUnknown, distance));
    }

    /**
     * 묶음 하나 (중복 없음, 우선순위 고정): 크기 확인 필요 → 비 오는 날 실내 → 산책하기 좋은 날 → 가까운 곳(1km) → 최근 확인 → 그 밖에
     */
    static RecommendGroup groupOf(List<RecommendReason> reasons, boolean sizeUnknown, double distance) {
        if (sizeUnknown) {
            return RecommendGroup.SIZE_CHECK;
        }
        if (reasons.contains(RecommendReason.RAINY_INDOOR)) {
            return RecommendGroup.RAINY_INDOOR;
        }
        if (reasons.contains(RecommendReason.GOOD_WALK)) {
            return RecommendGroup.GOOD_WALK;
        }
        if (distance <= NEAR_KM) {
            return RecommendGroup.NEAR;
        }
        if (reasons.contains(RecommendReason.FRESH)) {
            return RecommendGroup.RECENT;
        }
        return RecommendGroup.MORE;
    }

    private static double distanceOf(PlaceSearchResponseDto place) {
        return place.getDistanceKm() != null ? place.getDistanceKm() : Double.MAX_VALUE;
    }

    private record Point(RecommendReason reason, int points) {
    }
}
