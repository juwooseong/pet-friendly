package com.petspot.integration;

import com.petspot.api.place.dto.PlaceConfirmationResponseDto;
import com.petspot.api.review.dto.ReviewCreateRequestDto;
import com.petspot.api.review.dto.ReviewVisitRequestDto;
import com.petspot.application.place.PlaceConfirmationService;
import com.petspot.application.place.PlaceQueryService;
import com.petspot.application.review.ReviewService;
import com.petspot.domain.pet.entity.Pet;
import com.petspot.domain.pet.entity.PetGender;
import com.petspot.domain.pet.repository.PetRepository;
import com.petspot.domain.place.dto.PlaceSearchCondition;
import com.petspot.domain.place.dto.PlaceSearchResponseDto;
import com.petspot.domain.place.entity.Place;
import com.petspot.domain.place.repository.PlaceConfirmationRepository;
import com.petspot.domain.place.repository.PlaceRepository;
import com.petspot.domain.review.entity.VisitIndoor;
import com.petspot.domain.user.entity.User;
import com.petspot.domain.user.repository.UserRepository;
import com.petspot.global.error.exception.ConfirmDailyLimitException;
import com.petspot.global.error.exception.PlaceNotFoundException;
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
import java.time.ZonedDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 정보 최신성 (TSK-BE-049), 실DB: 마지막 확인일·오래된 정보, "아직 그대로예요", 방문 기록이 확인일을 바꾸는 것.
 */
@SpringBootTest
@Transactional
class PlaceFreshnessIntegrationTest {

    private static final GeometryFactory GEOMETRY_FACTORY = new GeometryFactory(new PrecisionModel(), 4326);

    @Autowired
    private PlaceConfirmationService confirmationService;
    @Autowired
    private PlaceQueryService placeQueryService;
    @Autowired
    private ReviewService reviewService;
    @Autowired
    private PlaceRepository placeRepository;
    @Autowired
    private PlaceConfirmationRepository confirmationRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private PetRepository petRepository;
    @Autowired
    private EntityManager entityManager;

    @Test
    @DisplayName("공식 기준일만 있으면 그 날이 마지막 확인일(OFFICIAL)이고 1년이 넘으면 오래된 정보, 날짜가 없으면 null이고 오래된 정보가 아니다")
    void official_date_and_stale_in_search_and_detail() {
        String tag = "최신성-" + UUID.randomUUID();
        Place old = savePlace(tag + "-old", ZonedDateTime.now().minusYears(2));
        Place recent = savePlace(tag + "-recent", ZonedDateTime.now().minusMonths(3));
        Place unknown = savePlace(tag + "-unknown", null);
        flushAndClear();

        PlaceSearchResponseDto detail = placeQueryService.getPlaceDetail(old.getId());
        assertThat(detail.getLastCheckedBy()).isEqualTo("OFFICIAL");
        assertThat(detail.getLastCheckedAt()).isEqualTo(detail.getSourceUpdatedAt());
        assertThat(detail.isStale()).isTrue();

        var results = placeQueryService.searchPlaces(PlaceSearchCondition.builder().keyword(tag).build(), PageRequest.of(0, 10))
                .getContent();
        assertThat(results).hasSize(3);
        PlaceSearchResponseDto recentItem = find(results, recent.getId());
        assertThat(recentItem.isStale()).isFalse();
        assertThat(recentItem.getLastCheckedBy()).isEqualTo("OFFICIAL");
        PlaceSearchResponseDto unknownItem = find(results, unknown.getId());
        assertThat(unknownItem.getLastCheckedAt()).isNull();
        assertThat(unknownItem.getLastCheckedBy()).isNull();
        assertThat(unknownItem.isStale()).isFalse();
    }

    @Test
    @DisplayName("\"아직 그대로예요\"는 오래된 정보를 오늘 방문자 확인(VISITOR)으로 바꾸고, 같은 날 다시 누르면 바꾸지 않는다")
    void confirm_refreshes_once_a_day() {
        Place place = savePlace("확인-" + UUID.randomUUID(), ZonedDateTime.now().minusYears(3));
        User user = saveUser();

        PlaceConfirmationResponseDto first = confirmationService.confirm(user.getId(), place.getId());
        PlaceConfirmationResponseDto again = confirmationService.confirm(user.getId(), place.getId());
        flushAndClear();

        assertThat(first.alreadyConfirmedToday()).isFalse();
        assertThat(first.lastCheckedBy()).isEqualTo("VISITOR");
        assertThat(first.stale()).isFalse();
        assertThat(again.alreadyConfirmedToday()).isTrue();
        assertThat(again.lastCheckedAt()).isEqualTo(first.lastCheckedAt());
        assertThat(confirmationRepository.count()).isPositive();

        PlaceSearchResponseDto detail = placeQueryService.getPlaceDetail(place.getId());
        assertThat(detail.getLastCheckedBy()).isEqualTo("VISITOR");
        assertThat(detail.isStale()).isFalse();
        // 다른 회원은 같은 날에도 확인할 수 있다
        assertThat(confirmationService.confirm(saveUser().getId(), place.getId()).alreadyConfirmedToday()).isFalse();
    }

    @Test
    @DisplayName("숨긴 장소는 확인할 수 없고(404), 하루 30곳을 넘으면 막는다")
    void hidden_place_and_daily_limit() {
        User user = saveUser();
        Place hidden = savePlace("숨김-" + UUID.randomUUID(), null);
        hidden.hideFromPublicData(ZonedDateTime.now());
        assertThatThrownBy(() -> confirmationService.confirm(user.getId(), hidden.getId()))
                .isInstanceOf(PlaceNotFoundException.class);

        for (int i = 0; i < PlaceConfirmationService.DAILY_LIMIT; i++) {
            confirmationService.confirm(user.getId(), savePlace("상한-" + i + "-" + UUID.randomUUID(), null).getId());
        }
        Place overLimit = savePlace("상한초과-" + UUID.randomUUID(), null);
        assertThatThrownBy(() -> confirmationService.confirm(user.getId(), overLimit.getId()))
                .isInstanceOf(ConfirmDailyLimitException.class);
    }

    @Test
    @DisplayName("같이 다녀왔어요 기록이 있는 리뷰는 방문자 확인일을 남기고, 기록 없는 리뷰는 남기지 않는다")
    void review_with_visit_marks_confirmed() {
        Place visited = savePlace("방문확인-" + UUID.randomUUID(), ZonedDateTime.now().minusYears(2));
        Place reviewedOnly = savePlace("리뷰만-" + UUID.randomUUID(), ZonedDateTime.now().minusYears(2));
        User user = saveUser();
        Pet pet = petRepository.save(Pet.create(user, "콩이", "푸들", PetGender.MALE, null, new BigDecimal("5.0"), true, true, null));

        reviewService.createReview(user.getId(), ReviewCreateRequestDto.builder()
                .placeId(visited.getId()).rating(5).content("그대로였어요")
                .visit(ReviewVisitRequestDto.builder().petId(pet.getId()).indoor(VisitIndoor.YES).build()).build());
        reviewService.createReview(user.getId(), ReviewCreateRequestDto.builder()
                .placeId(reviewedOnly.getId()).rating(4).content("좋아요").build());
        flushAndClear();

        assertThat(placeQueryService.getPlaceDetail(visited.getId()).getLastCheckedBy()).isEqualTo("VISITOR");
        assertThat(placeQueryService.getPlaceDetail(visited.getId()).isStale()).isFalse();
        assertThat(placeQueryService.getPlaceDetail(reviewedOnly.getId()).isStale()).isTrue();
    }

    private static PlaceSearchResponseDto find(java.util.List<PlaceSearchResponseDto> list, UUID id) {
        return list.stream().filter(p -> p.getId().equals(id)).findFirst().orElseThrow();
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    private User saveUser() {
        return userRepository.save(User.register("fresh-" + UUID.randomUUID() + "@petspot.com", "password123!", "확인자"));
    }

    private Place savePlace(String name, ZonedDateTime officialAt) {
        double lat = 34.0167;
        double lon = 124.5336;
        Place place = Place.builder()
                .name(name)
                .category("CAFE")
                .address("테스트 주소")
                .location(GEOMETRY_FACTORY.createPoint(new Coordinate(lon, lat)))
                .latitude(lat)
                .longitude(lon)
                .rating(BigDecimal.ZERO)
                .build();
        if (officialAt != null) {
            place.applyPublicDataModified(officialAt);
        }
        return placeRepository.save(place);
    }
}
