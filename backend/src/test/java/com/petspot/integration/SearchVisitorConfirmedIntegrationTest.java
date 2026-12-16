package com.petspot.integration;

import com.petspot.application.place.PlaceQueryService;
import com.petspot.domain.pet.entity.Pet;
import com.petspot.domain.pet.entity.PetGender;
import com.petspot.domain.pet.repository.PetRepository;
import com.petspot.domain.place.dto.PlaceSearchCondition;
import com.petspot.domain.place.dto.PlaceSearchResponseDto;
import com.petspot.domain.place.entity.Place;
import com.petspot.domain.place.repository.PlaceRepository;
import com.petspot.domain.review.entity.Review;
import com.petspot.domain.review.entity.ReviewVisit;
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
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 검색 목록의 "방문자 확인" (TSK-BE-047, ADR-018), 실DB.
 */
@SpringBootTest
@Transactional
class SearchVisitorConfirmedIntegrationTest {

    private static final GeometryFactory GEOMETRY_FACTORY = new GeometryFactory(new PrecisionModel(), 4326);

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
    @DisplayName("공식 크기 정보가 없는 장소에 고른 크기의 기록이 있을 때만 방문자 확인. 공식 정보·다른 크기·삭제한 리뷰는 아니다")
    void marks_only_unverified_places_with_visit_of_selected_size() {
        String prefix = "방문자확인-" + UUID.randomUUID();
        Place visited = savePlace(prefix + "-기록있음", null);
        Place otherSize = savePlace(prefix + "-대형기록", null);
        Place official = savePlace(prefix + "-공식", List.of("SMALL"));
        Place deletedOnly = savePlace(prefix + "-삭제", null);
        Place none = savePlace(prefix + "-기록없음", null);
        visit(visited, "5.0", false);
        visit(otherSize, "25.0", false);
        visit(official, "5.0", false);
        visit(deletedOnly, "5.0", true);
        entityManager.flush();
        entityManager.clear();

        Map<String, Boolean> marked = search(PlaceSearchCondition.builder().keyword(prefix).sizeCategory("SMALL").build());

        assertThat(marked).containsExactlyInAnyOrderEntriesOf(Map.of(
                prefix + "-기록있음", true,
                prefix + "-대형기록", false,
                prefix + "-공식", false,
                prefix + "-삭제", false,
                prefix + "-기록없음", false));
        assertThat(none.getId()).isNotNull();
    }

    @Test
    @DisplayName("'확인된 곳만 보기'는 공식 정보만 그대로 (방문 기록만 있는 곳은 들지 않는다), 크기를 고르지 않으면 표시하지 않는다")
    void verified_only_stays_official_and_no_size_no_mark() {
        String prefix = "방문자확인2-" + UUID.randomUUID();
        Place visited = savePlace(prefix + "-기록있음", null);
        savePlace(prefix + "-공식", List.of("SMALL"));
        visit(visited, "5.0", false);
        entityManager.flush();
        entityManager.clear();

        Map<String, Boolean> verifiedOnly = search(PlaceSearchCondition.builder()
                .keyword(prefix).sizeCategory("SMALL").sizeVerifiedOnly(true).build());
        assertThat(verifiedOnly).containsOnlyKeys(prefix + "-공식");

        Map<String, Boolean> noSize = search(PlaceSearchCondition.builder().keyword(prefix).build());
        assertThat(noSize.values()).containsOnly(false);
    }

    private Map<String, Boolean> search(PlaceSearchCondition condition) {
        return placeQueryService.searchPlaces(condition, PageRequest.of(0, 20)).getContent().stream()
                .collect(Collectors.toMap(PlaceSearchResponseDto::getName, PlaceSearchResponseDto::isVisitorSizeConfirmed));
    }

    /** 새 회원이 그 체중의 반려동물과 다녀온 리뷰를 남긴다 */
    private void visit(Place place, String weightKg, boolean deleted) {
        User user = userRepository.save(User.register("visitor-" + UUID.randomUUID() + "@petspot.com", "password123!", "방문자"));
        Pet pet = petRepository.save(Pet.create(user, "콩이", "믹스", PetGender.MALE, null, new BigDecimal(weightKg), true, true, null));
        Review review = Review.create(user, place, 5, "다녀왔어요", null);
        review.recordVisit(ReviewVisit.of(pet, VisitIndoor.UNKNOWN));
        if (deleted) {
            review.delete();
        }
        reviewRepository.save(review);
    }

    private Place savePlace(String name, List<String> allowedSizes) {
        double lat = 34.0167;
        double lon = 124.5336;
        return placeRepository.save(Place.builder()
                .name(name)
                .category("CAFE")
                .address("테스트 주소")
                .location(GEOMETRY_FACTORY.createPoint(new Coordinate(lon, lat)))
                .latitude(lat)
                .longitude(lon)
                .allowedSizes(allowedSizes)
                .rating(BigDecimal.ZERO)
                .build());
    }
}
