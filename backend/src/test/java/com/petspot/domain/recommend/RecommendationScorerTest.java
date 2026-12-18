package com.petspot.domain.recommend;

import com.petspot.domain.pet.entity.PetSizeCategory;
import com.petspot.domain.place.dto.PlaceSearchResponseDto;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** 맞춤 추천 점수·이유·묶음 규칙 (TSK-BE-050). 후보 쿼리·회원 상태는 RecommendationIntegrationTest(실DB) */
class RecommendationScorerTest {

    private static final ZonedDateTime NOW = ZonedDateTime.parse("2026-12-18T12:00:00+09:00[Asia/Seoul]");

    private static RecommendationScorer.Context ctx(PetSizeCategory size, String weather, String favorite) {
        return new RecommendationScorer.Context(size, weather, favorite, 10.0, NOW);
    }

    private static RecommendationScorer.Scored score(PlaceSearchResponseDto place, RecommendationScorer.Context ctx) {
        return RecommendationScorer.score(new RecommendationScorer.Candidate(place, false), ctx);
    }

    @Test
    @DisplayName("크기가 확인되면 25점·SIZE_OK, 크기 정보가 없으면 0점·SIZE_UNKNOWN이 맨 앞이고 '크기 확인 필요' 묶음")
    void sizeKnownVersusUnknown() {
        var ok = score(place("CAFE", 5.0).sizes("SMALL", "MEDIUM").build(), ctx(PetSizeCategory.SMALL, null, null));
        var unknown = score(place("CAFE", 5.0).build(), ctx(PetSizeCategory.SMALL, null, null));

        assertThat(ok.score() - unknown.score()).isEqualTo(25);
        assertThat(ok.reasons()).first().isEqualTo(RecommendReason.SIZE_OK);
        assertThat(ok.group()).isEqualTo(RecommendGroup.MORE);
        assertThat(unknown.reasons()).first().isEqualTo(RecommendReason.SIZE_UNKNOWN);
        assertThat(unknown.group()).isEqualTo(RecommendGroup.SIZE_CHECK);
    }

    @Test
    @DisplayName("로그인 전·반려동물 없음이면 크기 이유를 쓰지 않는다")
    void noPetNoSizeReason() {
        var scored = score(place("CAFE", 5.0).build(), ctx(null, null, null));
        assertThat(scored.reasons()).doesNotContain(RecommendReason.SIZE_OK, RecommendReason.SIZE_UNKNOWN);
        assertThat(scored.group()).isEqualTo(RecommendGroup.MORE);
    }

    @Test
    @DisplayName("거리 점수는 0km 25점에서 반경 끝 0점까지 줄어든다")
    void distancePoints() {
        int near = score(place("SHOPPING", 0.0).build(), ctx(null, null, null)).score();
        int half = score(place("SHOPPING", 5.0).build(), ctx(null, null, null)).score();
        int edge = score(place("SHOPPING", 10.0).build(), ctx(null, null, null)).score();
        assertThat(near).isEqualTo(25);
        assertThat(half).isEqualTo(13);
        assertThat(edge).isZero();
    }

    @Test
    @DisplayName("예보가 나쁘면 실내 확인 20점·RAINY_INDOOR, 실내 정보 없는 카페는 짐작 10점만(이유 없음), 실내 불가는 0점")
    void badWeatherIndoor() {
        var ctx = ctx(null, "BAD", null);
        var indoor = score(place("PARK", 5.0).indoor(true).build(), ctx);
        var guessed = score(place("CAFE", 5.0).build(), ctx);
        var outdoorOnly = score(place("CAFE", 5.0).indoor(false).build(), ctx);

        assertThat(indoor.reasons()).contains(RecommendReason.RAINY_INDOOR);
        assertThat(indoor.group()).isEqualTo(RecommendGroup.RAINY_INDOOR);
        assertThat(guessed.reasons()).doesNotContain(RecommendReason.RAINY_INDOOR);
        assertThat(indoor.score() - outdoorOnly.score()).isEqualTo(20);
        assertThat(guessed.score() - outdoorOnly.score()).isEqualTo(10);
    }

    @Test
    @DisplayName("예보가 좋으면 공원에 GOOD_WALK 10점, 보통이면 날씨 점수 없음")
    void goodWeatherPark() {
        var good = score(place("PARK", 5.0).build(), ctx(null, "GOOD", null));
        var normal = score(place("PARK", 5.0).build(), ctx(null, "NORMAL", null));
        assertThat(good.reasons()).contains(RecommendReason.GOOD_WALK);
        assertThat(good.group()).isEqualTo(RecommendGroup.GOOD_WALK);
        assertThat(good.score() - normal.score()).isEqualTo(10);
    }

    @Test
    @DisplayName("방문자가 30일 안에 확인하면 FRESH·최근 확인 묶음, 1년 안 공식 기준일은 점수만, 오래된 정보는 0점")
    void freshness() {
        var ctx = ctx(null, null, null);
        var visitor = score(place("CAFE", 5.0).confirmed(NOW.minusDays(3)).build(), ctx);
        var official = score(place("CAFE", 5.0).official(NOW.minusMonths(6)).build(), ctx);
        var stale = score(place("CAFE", 5.0).official(NOW.minusYears(2)).build(), ctx);

        assertThat(visitor.reasons()).contains(RecommendReason.FRESH);
        assertThat(visitor.group()).isEqualTo(RecommendGroup.RECENT);
        assertThat(official.reasons()).doesNotContain(RecommendReason.FRESH);
        assertThat(official.score() - stale.score()).isEqualTo(10);
    }

    @Test
    @DisplayName("평점 4 이상(리뷰 있음) 5점, 방문 기록 5점·VISITED, 즐겨찾기 유형 10점·LIKE_TYPE, 1km 안은 가까운 곳 묶음")
    void ratingVisitedLikeTypeNear() {
        var base = score(place("CAFE", 0.8).build(), ctx(null, null, null));
        var rated = score(place("CAFE", 0.8).rating("4.5", 3).build(), ctx(null, null, null));
        var visited = RecommendationScorer.score(new RecommendationScorer.Candidate(place("CAFE", 0.8).build(), true), ctx(null, null, null));
        var liked = score(place("CAFE", 0.8).build(), ctx(null, null, "CAFE"));

        assertThat(rated.score() - base.score()).isEqualTo(5);
        assertThat(visited.score() - base.score()).isEqualTo(5);
        assertThat(visited.reasons()).contains(RecommendReason.VISITED);
        assertThat(liked.score() - base.score()).isEqualTo(10);
        assertThat(liked.reasons()).first().isEqualTo(RecommendReason.NEAR);
        assertThat(liked.reasons()).contains(RecommendReason.LIKE_TYPE);
        assertThat(base.group()).isEqualTo(RecommendGroup.NEAR);
    }

    @Test
    @DisplayName("점수 높은 순으로 10곳까지, 같은 유형은 4곳까지, 쇼핑은 2곳까지")
    void pickLimitAndCategoryCap() {
        List<RecommendationScorer.Candidate> candidates = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            candidates.add(new RecommendationScorer.Candidate(place("SHOPPING", 0.1 * i).build(), false));
        }
        for (int i = 0; i < 8; i++) {
            candidates.add(new RecommendationScorer.Candidate(place("CAFE", 3 + 0.1 * i).build(), false));
        }
        for (int i = 0; i < 3; i++) {
            candidates.add(new RecommendationScorer.Candidate(place("PARK", 6 + i).build(), false));
        }
        for (int i = 0; i < 3; i++) {
            candidates.add(new RecommendationScorer.Candidate(place("HOTEL", 9 + 0.1 * i).build(), false));
        }

        var picked = RecommendationScorer.pick(candidates, ctx(null, null, null));

        assertThat(picked).hasSize(10);
        assertThat(picked.stream().filter(s -> s.place().getCategory().equals("SHOPPING"))).hasSize(2);
        assertThat(picked.stream().filter(s -> s.place().getCategory().equals("CAFE"))).hasSize(4);
        assertThat(picked.stream().filter(s -> s.place().getCategory().equals("PARK"))).hasSize(3);
        assertThat(picked.stream().filter(s -> s.place().getCategory().equals("HOTEL"))).hasSize(1);
        assertThat(picked).isSortedAccordingTo((a, b) -> Integer.compare(b.score(), a.score()));
    }

    // --- 장소 만들기 ---

    private static Builder place(String category, double distanceKm) {
        return new Builder(category, distanceKm);
    }

    private static final class Builder {
        private final String category;
        private final double distanceKm;
        private List<String> sizes;
        private Boolean indoor;
        private ZonedDateTime official;
        private ZonedDateTime confirmed;
        private BigDecimal rating = BigDecimal.ZERO;
        private int reviewCount;

        Builder(String category, double distanceKm) {
            this.category = category;
            this.distanceKm = distanceKm;
        }

        Builder sizes(String... sizes) { this.sizes = List.of(sizes); return this; }
        Builder indoor(boolean indoor) { this.indoor = indoor; return this; }
        Builder official(ZonedDateTime at) { this.official = at; return this; }
        Builder confirmed(ZonedDateTime at) { this.confirmed = at; return this; }
        Builder rating(String rating, int count) { this.rating = new BigDecimal(rating); this.reviewCount = count; return this; }

        PlaceSearchResponseDto build() {
            return new PlaceSearchResponseDto(UUID.randomUUID(), null, "장소", category, category, "주소", 37.5, 127.0,
                    null, null, null, null, rating, reviewCount, null, sizes, distanceKm,
                    null, null, null, null, null, indoor, null, official, confirmed);
        }
    }
}
