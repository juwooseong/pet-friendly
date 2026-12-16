package com.petspot.integration;

import com.petspot.api.review.dto.ReviewCreateRequestDto;
import com.petspot.api.review.dto.ReviewResponseDto;
import com.petspot.api.review.dto.ReviewVisitRequestDto;
import com.petspot.application.place.PlaceQueryService;
import com.petspot.application.review.ReviewService;
import com.petspot.domain.pet.entity.Pet;
import com.petspot.domain.pet.entity.PetGender;
import com.petspot.domain.pet.repository.PetRepository;
import com.petspot.domain.place.dto.PlaceVisitSummaryDto;
import com.petspot.domain.place.entity.Place;
import com.petspot.domain.place.repository.PlaceRepository;
import com.petspot.domain.review.entity.VisitIndoor;
import com.petspot.domain.review.repository.ReviewRepository;
import com.petspot.domain.user.entity.User;
import com.petspot.domain.user.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.PrecisionModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * "같이 다녀왔어요" 기록 저장과 장소 상세 방문자 기록 집계 (TSK-BE-044), 실DB.
 */
@SpringBootTest
@Transactional
class ReviewVisitIntegrationTest {

    private static final GeometryFactory GEOMETRY_FACTORY = new GeometryFactory(new PrecisionModel(), 4326);

    @Autowired
    private ReviewService reviewService;
    @Autowired
    private PlaceQueryService placeQueryService;
    @Autowired
    private PlaceRepository placeRepository;
    @Autowired
    private ReviewRepository reviewRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private PetRepository petRepository;
    @Autowired
    private EntityManager entityManager;

    @Test
    @DisplayName("상세 방문자 기록은 크기별 수·실내 예/아니오 수·가장 무거운 체중을 모으고, 삭제한 리뷰와 기록 없는 리뷰는 빠진다")
    void detail_visit_summary_counts_active_visits_only() {
        Place place = savePlace("방문기록-" + UUID.randomUUID());
        writeReview(place, "4.0", VisitIndoor.YES);
        writeReview(place, "8.5", VisitIndoor.NO);
        writeReview(place, "14.0", null);
        writeReview(place, null, null); // 기록 없는 리뷰
        ReviewResponseDto deleted = writeReview(place, "30.0", VisitIndoor.YES);
        reviewService.deleteReview(deleted.getUserId(), deleted.getId());
        entityManager.flush();
        entityManager.clear();

        PlaceVisitSummaryDto summary = placeQueryService.getPlaceDetail(place.getId()).getVisitSummary();

        assertThat(summary.count()).isEqualTo(3);
        assertThat(summary.sizeCounts()).containsExactly(
                java.util.Map.entry("SMALL", 2L), java.util.Map.entry("MEDIUM", 1L), java.util.Map.entry("LARGE", 0L));
        assertThat(summary.indoorYes()).isEqualTo(1);
        assertThat(summary.indoorNo()).isEqualTo(1);
        assertThat(summary.maxWeightKg()).isEqualByComparingTo("14.0");
        // 장소의 공식 정책 칸은 바뀌지 않는다
        assertThat(placeRepository.findById(place.getId()).orElseThrow().getAllowedSizes()).isNullOrEmpty();
    }

    @Test
    @DisplayName("기록은 그때 체중을 남겨, 나중에 반려동물 체중이 바뀌어도 리뷰의 기록은 그대로다")
    void visit_keeps_weight_at_time_of_review() {
        Place place = savePlace("방문기록체중-" + UUID.randomUUID());
        User user = saveUser();
        Pet pet = petRepository.save(Pet.create(user, "초코", "푸들", PetGender.MALE, null, new BigDecimal("6.0"), true, true, null));
        reviewService.createReview(user.getId(), ReviewCreateRequestDto.builder()
                .placeId(place.getId()).rating(5).content("좋았어요")
                .visit(ReviewVisitRequestDto.builder().petId(pet.getId()).indoor(VisitIndoor.YES).build()).build());
        pet.changeWeight(new BigDecimal("22.0"));
        entityManager.flush();
        entityManager.clear();

        List<ReviewResponseDto> reviews = reviewService.getPlaceReviews(place.getId());

        assertThat(reviews).hasSize(1);
        assertThat(reviews.get(0).getVisit().petSize()).isEqualTo("SMALL");
        assertThat(reviews.get(0).getVisit().petWeightKg()).isEqualByComparingTo("6.0");
    }

    @Test
    @DisplayName("방문 기록이 없는 장소의 상세는 빈 집계")
    void detail_without_visits_returns_empty_summary() {
        Place place = savePlace("방문기록없음-" + UUID.randomUUID());

        PlaceVisitSummaryDto summary = placeQueryService.getPlaceDetail(place.getId()).getVisitSummary();

        assertThat(summary.count()).isZero();
        assertThat(summary.maxWeightKg()).isNull();
        assertThat(summary.sizeCounts()).containsOnlyKeys("SMALL", "MEDIUM", "LARGE");
    }

    /** 새 회원이 리뷰를 쓴다. weightKg가 있으면 그 체중의 반려동물과 같이 다녀왔어요 기록을 남긴다 */
    private ReviewResponseDto writeReview(Place place, String weightKg, VisitIndoor indoor) {
        User user = saveUser();
        ReviewCreateRequestDto.ReviewCreateRequestDtoBuilder request = ReviewCreateRequestDto.builder()
                .placeId(place.getId()).rating(4).content("다녀왔어요");
        if (weightKg != null) {
            Pet pet = petRepository.save(Pet.create(user, "콩이", "웰시코기", PetGender.MALE, null, new BigDecimal(weightKg), true, true, null));
            request.visit(ReviewVisitRequestDto.builder().petId(pet.getId()).indoor(indoor).build());
        }
        return reviewService.createReview(user.getId(), request.build());
    }

    private User saveUser() {
        return userRepository.save(User.register("visit-" + UUID.randomUUID() + "@petspot.com", "password123!", "방문자"));
    }

    private Place savePlace(String name) {
        double lat = 34.0167;
        double lon = 124.5336;
        return placeRepository.save(Place.builder()
                .name(name)
                .category("CAFE")
                .address("테스트 주소")
                .location(GEOMETRY_FACTORY.createPoint(new Coordinate(lon, lat)))
                .latitude(lat)
                .longitude(lon)
                .rating(BigDecimal.ZERO)
                .build());
    }
}
