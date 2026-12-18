package com.petspot.integration;

import com.petspot.api.recommend.dto.RecommendationResponse;
import com.petspot.api.review.dto.ReviewCreateRequestDto;
import com.petspot.api.review.dto.ReviewVisitRequestDto;
import com.petspot.api.walk.dto.WalkForecastResponse;
import com.petspot.application.recommend.RecommendationService;
import com.petspot.application.review.ReviewService;
import com.petspot.application.walk.WalkForecastService;
import com.petspot.domain.favorite.entity.Favorite;
import com.petspot.domain.favorite.repository.FavoriteRepository;
import com.petspot.domain.pet.entity.Pet;
import com.petspot.domain.pet.entity.PetGender;
import com.petspot.domain.pet.repository.PetRepository;
import com.petspot.domain.place.entity.Place;
import com.petspot.domain.place.repository.PlaceRepository;
import com.petspot.domain.recommend.RecommendGroup;
import com.petspot.domain.recommend.RecommendReason;
import com.petspot.domain.review.entity.VisitIndoor;
import com.petspot.domain.user.entity.User;
import com.petspot.domain.user.repository.UserRepository;
import com.petspot.global.error.exception.WalkIndexUnavailableException;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.PrecisionModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.BDDMockito.given;

/**
 * 맞춤 추천 (TSK-BE-050), 실DB: 후보 거르기(크기·체중·[]·숨김·병원), 회원 상태(PET·NO_PET·GUEST), 방문 기록·즐겨찾기 유형,
 * 10km → 30km 넓히기, 산책 예보 실패. 산책 예보만 가짜(바깥 API). 실제 장소와 겹치지 않게 바다 위 좌표를 쓴다.
 */
@SpringBootTest
@Transactional
class RecommendationIntegrationTest {

    private static final GeometryFactory GEOMETRY_FACTORY = new GeometryFactory(new PrecisionModel(), 4326);
    private static final double KM_LAT = 1.0 / 111.0;

    @Autowired
    private RecommendationService recommendationService;
    @Autowired
    private ReviewService reviewService;
    @Autowired
    private PlaceRepository placeRepository;
    @Autowired
    private PetRepository petRepository;
    @Autowired
    private FavoriteRepository favoriteRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private EntityManager entityManager;
    @MockBean
    private WalkForecastService walkForecastService;

    @Test
    @DisplayName("대표 반려동물이 있으면 들어갈 수 없는 곳(다른 크기만·[]·체중 초과)·숨김·병원을 빼고, 크기 모르는 곳은 확인 필요로, "
            + "비 오는 날 실내·방문 기록·즐겨찾기 유형을 이유로 준다")
    void petMode() {
        double lat = 33.20, lng = 124.20;
        forecast("BAD", "나쁨");
        User user = saveUser();
        petRepository.save(Pet.create(user, "콩이", "푸들", PetGender.MALE, null, new BigDecimal("6.2"), true, true, null));

        Place cafeOk = save("CAFE", lat, lng, 0.5, List.of("SMALL"), null, true);
        Place cafeLarge = save("CAFE", lat, lng, 0.6, List.of("LARGE"), null, null);
        Place cafeNone = save("CAFE", lat, lng, 0.7, List.of(), null, null);
        Place cafeHeavy = save("CAFE", lat, lng, 0.8, null, new BigDecimal("5.0"), null);
        Place parkUnknown = save("PARK", lat, lng, 2.0, null, null, null);
        Place hotelVisited = save("HOTEL", lat, lng, 3.0, List.of("SMALL", "MEDIUM"), null, null);
        Place culture = save("CULTURE", lat, lng, 4.0, List.of("SMALL"), null, null);
        Place hidden = save("SHOPPING", lat, lng, 0.3, null, null, null);
        hidden.hideFromPublicData(ZonedDateTime.now());
        Place hospital = save("HOSPITAL", lat, lng, 0.2, null, null, null);
        for (int i = 0; i < 6; i++) {
            save("SHOPPING", lat, lng, 5.0 + i * 0.5, List.of("SMALL"), null, null);
        }
        favoriteRepository.save(Favorite.create(user, culture));
        visit(hotelVisited);
        flushAndClear();

        RecommendationResponse result = recommendationService.recommend(user.getId(), lat, lng);

        assertThat(result.mode()).isEqualTo("PET");
        assertThat(result.pet().name()).isEqualTo("콩이");
        assertThat(result.pet().sizeCategory()).isEqualTo("SMALL");
        assertThat(result.weather().grade()).isEqualTo("BAD");
        assertThat(result.radiusKm()).isEqualTo(10);
        assertThat(result.expanded()).isFalse();
        List<UUID> ids = result.places().stream().map(i -> i.place().getId()).toList();
        assertThat(ids).contains(cafeOk.getId(), parkUnknown.getId(), hotelVisited.getId(), culture.getId())
                .doesNotContain(cafeLarge.getId(), cafeNone.getId(), cafeHeavy.getId(), hidden.getId(), hospital.getId());
        assertThat(result.places().stream().filter(i -> i.place().getCategory().equals("SHOPPING"))).hasSize(4);

        RecommendationResponse.Item ok = item(result, cafeOk);
        assertThat(ok.reasons()).contains(RecommendReason.SIZE_OK, RecommendReason.RAINY_INDOOR);
        assertThat(ok.group()).isEqualTo(RecommendGroup.RAINY_INDOOR);
        assertThat(ok.place().getDistanceKm()).isBetween(0.4, 0.6);
        // 크기 확인·실내 확인된 가까운 카페가 크기 모르는 공원보다 위
        assertThat(ok.score()).isGreaterThan(item(result, parkUnknown).score());
        assertThat(result.places()).isSortedAccordingTo((a, b) -> Integer.compare(b.score(), a.score()));

        RecommendationResponse.Item unknown = item(result, parkUnknown);
        assertThat(unknown.reasons()).first().isEqualTo(RecommendReason.SIZE_UNKNOWN);
        assertThat(unknown.group()).isEqualTo(RecommendGroup.SIZE_CHECK);

        assertThat(item(result, hotelVisited).reasons()).contains(RecommendReason.VISITED, RecommendReason.FRESH);
        assertThat(item(result, culture).reasons()).contains(RecommendReason.LIKE_TYPE);
    }

    @Test
    @DisplayName("로그인 전이면 크기 없이 추천하고, 산책 예보를 받지 못하면 날씨 없이, 10km 안이 부족하면 30km로 넓힌다")
    void guestWithoutWeatherExpands() {
        double lat = 33.30, lng = 124.60;
        given(walkForecastService.getForecast(anyDouble(), anyDouble())).willThrow(new WalkIndexUnavailableException());
        Place near = save("CAFE", lat, lng, 3.0, List.of("LARGE"), null, null);
        Place far = save("PARK", lat, lng, 15.0, null, null, null);
        Place tooFar = save("PARK", lat, lng, 40.0, null, null, null);
        flushAndClear();

        RecommendationResponse result = recommendationService.recommend(null, lat, lng);

        assertThat(result.mode()).isEqualTo("GUEST");
        assertThat(result.pet()).isNull();
        assertThat(result.weather()).isNull();
        assertThat(result.radiusKm()).isEqualTo(30);
        assertThat(result.expanded()).isTrue();
        assertThat(result.places().stream().map(i -> i.place().getId()))
                .containsExactly(near.getId(), far.getId())
                .doesNotContain(tooFar.getId());
        assertThat(result.places()).allSatisfy(i ->
                assertThat(i.reasons()).doesNotContain(RecommendReason.SIZE_OK, RecommendReason.SIZE_UNKNOWN));
    }

    @Test
    @DisplayName("로그인했지만 반려동물이 없으면 NO_PET, 맑은 날 공원은 산책하기 좋은 날 묶음")
    void noPetGoodWeather() {
        double lat = 33.40, lng = 124.30;
        forecast("GOOD", "좋음");
        User user = saveUser();
        Place park = save("PARK", lat, lng, 2.0, null, null, null);
        flushAndClear();

        RecommendationResponse result = recommendationService.recommend(user.getId(), lat, lng);

        assertThat(result.mode()).isEqualTo("NO_PET");
        assertThat(result.pet()).isNull();
        RecommendationResponse.Item item = item(result, park);
        assertThat(item.reasons()).contains(RecommendReason.GOOD_WALK);
        assertThat(item.group()).isEqualTo(RecommendGroup.GOOD_WALK);
    }

    // --- 준비 ---

    private void forecast(String grade, String label) {
        WalkForecastResponse.Day today = new WalkForecastResponse.Day(LocalDate.now(), 30, grade, label, "안내", List.of(),
                null, null, null, null, null, null, List.of(), List.of());
        given(walkForecastService.getForecast(anyDouble(), anyDouble()))
                .willReturn(new WalkForecastResponse(List.of(today), null, LocalDateTime.now(), false));
    }

    private static RecommendationResponse.Item item(RecommendationResponse result, Place place) {
        return result.places().stream().filter(i -> i.place().getId().equals(place.getId())).findFirst().orElseThrow();
    }

    /** 다른 회원이 같은 크기(소형) 반려동물과 다녀온 기록 */
    private void visit(Place place) {
        User other = saveUser();
        Pet otherPet = petRepository.save(Pet.create(other, "보리", "말티즈", PetGender.FEMALE, null, new BigDecimal("4.0"), true, true, null));
        reviewService.createReview(other.getId(), ReviewCreateRequestDto.builder()
                .placeId(place.getId()).rating(5).content("같이 다녀왔어요")
                .visit(ReviewVisitRequestDto.builder().petId(otherPet.getId()).indoor(VisitIndoor.YES).build()).build());
    }

    private User saveUser() {
        return userRepository.save(User.register("recommend-" + UUID.randomUUID() + "@petspot.com", "password123!", "추천"));
    }

    /** 중심에서 북쪽으로 km만큼 떨어진 장소 */
    private Place save(String category, double lat, double lng, double km, List<String> sizes, BigDecimal maxWeight,
                       Boolean indoor) {
        double placeLat = lat + km * KM_LAT;
        return placeRepository.save(Place.builder()
                .name("추천-" + category + "-" + UUID.randomUUID())
                .category(category)
                .categoryName(category)
                .address("테스트 주소")
                .location(GEOMETRY_FACTORY.createPoint(new Coordinate(lng, placeLat)))
                .latitude(placeLat)
                .longitude(lng)
                .rating(BigDecimal.ZERO)
                .reviewCount(0)
                .allowedSizes(sizes)
                .maxWeightLimitKg(maxWeight)
                .isIndoorAllowed(indoor)
                .build());
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }
}
