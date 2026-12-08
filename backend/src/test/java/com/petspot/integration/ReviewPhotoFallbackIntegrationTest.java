package com.petspot.integration;

import com.petspot.application.place.PlaceQueryService;
import com.petspot.domain.place.dto.PlaceSearchCondition;
import com.petspot.domain.place.dto.PlaceSearchResponseDto;
import com.petspot.domain.place.entity.Place;
import com.petspot.domain.place.repository.PlaceRepository;
import com.petspot.domain.review.entity.Review;
import com.petspot.domain.review.repository.ReviewRepository;
import com.petspot.domain.user.entity.User;
import com.petspot.domain.user.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 공식 사진이 없으면 최신 리뷰 사진을 "방문자 사진"으로 (TSK-BE-039).
 */
@SpringBootTest
@Transactional
class ReviewPhotoFallbackIntegrationTest {

    private static final GeometryFactory GEOMETRY_FACTORY = new GeometryFactory(new PrecisionModel(), 4326);
    /** 실제 장소가 없는 서해 바다 위 좌표 (PlaceSearchSizeAndDistanceIntegrationTest와 같은 방식) */
    private static final double LAT = 34.0167;
    private static final double LON = 124.5336;

    private static final String OLD_PHOTO = "/api/v1/review-images/" + "a".repeat(32) + ".jpg";
    private static final String NEW_PHOTO = "/api/v1/review-images/" + "b".repeat(32) + ".jpg";
    private static final String DELETED_PHOTO = "/api/v1/review-images/" + "c".repeat(32) + ".jpg";

    @Autowired
    private PlaceQueryService placeQueryService;
    @Autowired
    private PlaceRepository placeRepository;
    @Autowired
    private ReviewRepository reviewRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private EntityManager entityManager;

    @Test
    @DisplayName("공식 사진이 없으면 삭제되지 않은 최신 리뷰 사진을 방문자 사진으로, 공식 사진이 있으면 채우지 않는다")
    void search_and_detail_fill_review_photo_only_without_official_photo() throws InterruptedException {
        String prefix = "방문자사진-" + UUID.randomUUID();
        Place noPhoto = savePlace(prefix + "-공식없음", null, 0.001);
        Place official = savePlace(prefix + "-공식있음", "https://tong.visitkorea.or.kr/a.jpg", 0.002);
        User a = saveUser("a");
        User b = saveUser("b");
        User c = saveUser("c");

        reviewRepository.save(Review.create(a, noPhoto, 5, "예전 사진", OLD_PHOTO));
        flushAndWait();
        reviewRepository.save(Review.create(b, noPhoto, 4, "최신 사진", NEW_PHOTO));
        flushAndWait();
        Review deleted = reviewRepository.save(Review.create(c, noPhoto, 3, "삭제한 리뷰", DELETED_PHOTO));
        deleted.delete();
        reviewRepository.save(Review.create(a, official, 5, "공식 사진 있는 곳", OLD_PHOTO));
        entityManager.flush();

        List<PlaceSearchResponseDto> results = placeQueryService.searchPlaces(
                PlaceSearchCondition.builder().keyword(prefix).build());
        PlaceSearchResponseDto noPhotoResult = find(results, noPhoto.getId());
        assertThat(noPhotoResult.getReviewImageUrl()).isEqualTo(NEW_PHOTO);
        assertThat(noPhotoResult.getReviewThumbnailUrl()).isEqualTo(NEW_PHOTO.replace(".jpg", "_thumb.jpg"));
        assertThat(find(results, official.getId()).getReviewImageUrl()).isNull();

        assertThat(placeQueryService.getPlaceDetail(noPhoto.getId()).getReviewImageUrl()).isEqualTo(NEW_PHOTO);
        assertThat(placeQueryService.getPlaceDetail(official.getId()).getReviewImageUrl()).isNull();
    }

    @Test
    @DisplayName("평점순에서 리뷰 사진만 있는 장소도 사진 있는 장소로 보고 사진 없는 장소보다 먼저 온다 (삭제한 리뷰 사진은 제외)")
    void rating_sort_treats_review_photo_as_photo() {
        String prefix = "방문자사진정렬-" + UUID.randomUUID();
        Place none = savePlace(prefix + "-사진없음", null, 0.001);
        Place deletedOnly = savePlace(prefix + "-삭제사진만", null, 0.002);
        Place reviewOnly = savePlace(prefix + "-리뷰사진", null, 0.003);
        User a = saveUser("sort-a");
        reviewRepository.save(Review.create(a, reviewOnly, 5, "사진 있어요", NEW_PHOTO));
        reviewRepository.save(Review.create(a, deletedOnly, 5, "지운 리뷰", DELETED_PHOTO)).delete();
        reviewRepository.save(Review.create(a, none, 5, "사진 없는 리뷰", null));
        entityManager.flush();

        List<String> names = placeQueryService.searchPlaces(PlaceSearchCondition.builder().keyword(prefix).build())
                .stream().map(PlaceSearchResponseDto::getName).toList();

        assertThat(names).hasSize(3);
        assertThat(names.get(0)).isEqualTo(prefix + "-리뷰사진");
        assertThat(names.subList(1, 3)).containsExactlyInAnyOrder(prefix + "-사진없음", prefix + "-삭제사진만");
    }

    private void flushAndWait() throws InterruptedException {
        entityManager.flush();
        Thread.sleep(5); // 작성 시각이 같아지지 않게
    }

    private PlaceSearchResponseDto find(List<PlaceSearchResponseDto> results, UUID id) {
        return results.stream().filter(r -> r.getId().equals(id)).findFirst().orElseThrow();
    }

    private User saveUser(String suffix) {
        return userRepository.save(User.register(
                "review-photo-" + suffix + "-" + UUID.randomUUID() + "@petspot.com", "password123!", "방문자" + suffix));
    }

    private Place savePlace(String name, String imageUrl, double offset) {
        return placeRepository.save(Place.builder()
                .name(name)
                .category("PARK")
                .address("테스트 주소")
                .location(point(LAT + offset, LON + offset))
                .latitude(LAT + offset)
                .longitude(LON + offset)
                .imageUrl(imageUrl)
                .rating(BigDecimal.ZERO)
                .build());
    }

    private Point point(double lat, double lon) {
        return GEOMETRY_FACTORY.createPoint(new Coordinate(lon, lat));
    }
}
