package com.petspot.application.review;

import com.petspot.api.review.dto.ReviewCreateRequestDto;
import com.petspot.api.review.dto.ReviewResponseDto;
import com.petspot.api.review.dto.ReviewUpdateRequestDto;
import com.petspot.api.review.dto.ReviewVisitRequestDto;
import com.petspot.domain.pet.entity.Pet;
import com.petspot.domain.pet.entity.PetGender;
import com.petspot.domain.pet.repository.PetRepository;
import com.petspot.domain.place.entity.Place;
import com.petspot.domain.place.repository.PlaceRepository;
import com.petspot.domain.review.entity.Review;
import com.petspot.domain.review.entity.ReviewVisit;
import com.petspot.domain.review.entity.VisitIndoor;
import com.petspot.domain.review.repository.ReviewRepository;
import com.petspot.domain.user.entity.User;
import com.petspot.domain.user.repository.UserRepository;
import com.petspot.global.error.exception.DuplicateReviewException;
import com.petspot.global.error.exception.PetNotFoundException;
import com.petspot.global.error.exception.ReviewAccessDeniedException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

class ReviewServiceTest {

    @Mock
    private ReviewRepository reviewRepository;

    @Mock
    private PlaceRepository placeRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PetRepository petRepository;

    @InjectMocks
    private ReviewService reviewService;

    private User mockUser;
    private User otherUser;
    private Place mockPlace;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);

        mockUser = User.register("user@petspot.com", "hash", "리뷰어");
        otherUser = User.register("other@petspot.com", "hash", "타인");

        mockPlace = Place.builder()
                .id(UUID.randomUUID())
                .name("멍멍 카페")
                .rating(BigDecimal.valueOf(5.0))
                .reviewCount(0)
                .build();
    }

    @Test
    @DisplayName("신규 리뷰 등록 성공 및 Place 평점/리뷰 수 동기화 검증")
    void createReview_Success() {
        // given
        UUID userId = mockUser.getId();
        UUID placeId = mockPlace.getId();

        ReviewCreateRequestDto request = ReviewCreateRequestDto.builder()
                .placeId(placeId)
                .rating(5)
                .content("정말 친절하고 깨끗해요!")
                .build();

        given(userRepository.findById(userId)).willReturn(Optional.of(mockUser));
        given(placeRepository.findById(placeId)).willReturn(Optional.of(mockPlace));
        given(reviewRepository.existsByUserIdAndPlaceId(userId, placeId)).willReturn(false);

        Review mockSavedReview = Review.create(mockUser, mockPlace, 5, "정말 친절하고 깨끗해요!", null);
        given(reviewRepository.save(any(Review.class))).willReturn(mockSavedReview);

        given(reviewRepository.averageRatingByPlaceId(placeId)).willReturn(5.0);
        given(reviewRepository.countByPlaceId(placeId)).willReturn(1L);

        // when
        ReviewResponseDto response = reviewService.createReview(userId, request);

        // then
        assertThat(response).isNotNull();
        assertThat(response.getRating()).isEqualTo(5);
        assertThat(response.getContent()).isEqualTo("정말 친절하고 깨끗해요!");
        assertThat(mockPlace.getRating()).isEqualTo(BigDecimal.valueOf(5.0));
        assertThat(mockPlace.getReviewCount()).isEqualTo(1);

        verify(reviewRepository).save(any(Review.class));
        verify(reviewRepository).averageRatingByPlaceId(placeId);
    }

    @Test
    @DisplayName("동일 장소 중복 리뷰 등록 시 DuplicateReviewException 예외 발생")
    void createReview_Duplicate_ThrowsException() {
        // given
        UUID userId = mockUser.getId();
        UUID placeId = mockPlace.getId();

        ReviewCreateRequestDto request = ReviewCreateRequestDto.builder()
                .placeId(placeId)
                .rating(4)
                .content("두 번째 리뷰 시도")
                .build();

        given(userRepository.findById(userId)).willReturn(Optional.of(mockUser));
        given(placeRepository.findById(placeId)).willReturn(Optional.of(mockPlace));
        given(reviewRepository.existsByUserIdAndPlaceId(userId, placeId)).willReturn(true);

        // when & then
        assertThatThrownBy(() -> reviewService.createReview(userId, request))
                .isInstanceOf(DuplicateReviewException.class)
                .hasMessage("이미 이 장소에 리뷰를 작성하셨습니다.");
    }

    @Test
    @DisplayName("리뷰 사진은 이 서버에 올린 사진 주소만 받는다 (다른 사이트 주소는 400)")
    void createReview_ExternalImageUrl_ThrowsException() {
        UUID userId = mockUser.getId();
        UUID placeId = mockPlace.getId();
        ReviewCreateRequestDto request = ReviewCreateRequestDto.builder()
                .placeId(placeId)
                .rating(5)
                .content("사진 첨부")
                .imageUrl("https://evil.example.com/a.jpg")
                .build();

        given(userRepository.findById(userId)).willReturn(Optional.of(mockUser));
        given(placeRepository.findById(placeId)).willReturn(Optional.of(mockPlace));
        given(reviewRepository.existsByUserIdAndPlaceId(userId, placeId)).willReturn(false);

        assertThatThrownBy(() -> reviewService.createReview(userId, request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("리뷰 사진 주소");
    }

    @Test
    @DisplayName("리뷰 수정 성공 및 Place 평점 동기화 검증")
    void updateReview_Success() {
        // given
        UUID userId = mockUser.getId();
        Review review = Review.create(mockUser, mockPlace, 3, "보통이에요", null);
        UUID reviewId = review.getId();

        ReviewUpdateRequestDto request = ReviewUpdateRequestDto.builder()
                .rating(5)
                .content("생각해보니 정말 좋았습니다!")
                .build();

        given(reviewRepository.findById(reviewId)).willReturn(Optional.of(review));
        given(placeRepository.findById(mockPlace.getId())).willReturn(Optional.of(mockPlace));
        given(reviewRepository.averageRatingByPlaceId(mockPlace.getId())).willReturn(5.0);
        given(reviewRepository.countByPlaceId(mockPlace.getId())).willReturn(1L);

        // when
        ReviewResponseDto response = reviewService.updateReview(userId, reviewId, request);

        // then
        assertThat(response.getRating()).isEqualTo(5);
        assertThat(response.getContent()).isEqualTo("생각해보니 정말 좋았습니다!");
        assertThat(mockPlace.getRating()).isEqualTo(BigDecimal.valueOf(5.0));
    }

    @Test
    @DisplayName("리뷰 삭제 (Soft Delete) 성공 및 Place 평점/개수 재계산 동기화 검증")
    void deleteReview_Success() {
        // given
        UUID userId = mockUser.getId();
        Review review = Review.create(mockUser, mockPlace, 4, "삭제할 리뷰", null);
        UUID reviewId = review.getId();

        given(reviewRepository.findById(reviewId)).willReturn(Optional.of(review));
        given(placeRepository.findById(mockPlace.getId())).willReturn(Optional.of(mockPlace));
        given(reviewRepository.averageRatingByPlaceId(mockPlace.getId())).willReturn(null);
        given(reviewRepository.countByPlaceId(mockPlace.getId())).willReturn(0L);

        // when
        reviewService.deleteReview(userId, reviewId);

        // then
        assertThat(review.isDeleted()).isTrue();
        assertThat(mockPlace.getRating()).isEqualTo(BigDecimal.valueOf(0.0));
        assertThat(mockPlace.getReviewCount()).isEqualTo(0);
    }

    @Test
    @DisplayName("타인의 리뷰 수정 시도 시 ReviewAccessDeniedException 발생")
    void updateReview_OtherUser_ThrowsException() {
        // given
        UUID userId = mockUser.getId();
        Review otherReview = Review.create(otherUser, mockPlace, 4, "남의 리뷰", null);
        UUID reviewId = otherReview.getId();

        given(reviewRepository.findById(reviewId)).willReturn(Optional.of(otherReview));

        // when & then
        assertThatThrownBy(() -> reviewService.updateReview(userId, reviewId, ReviewUpdateRequestDto.builder().rating(5).content("수정시도").build()))
                .isInstanceOf(ReviewAccessDeniedException.class)
                .hasMessage("해당 리뷰를 수정 또는 삭제할 권한이 없습니다.");
    }

    @Test
    @DisplayName("같이 다녀왔어요: 내 반려동물의 지금 크기·체중과 실내 여부를 리뷰에 남기고, 실내를 안 고르면 모름 (TSK-BE-044)")
    void createReview_WithVisit_SavesPetSnapshot() {
        UUID userId = mockUser.getId();
        Pet pet = Pet.create(mockUser, "초코", "보더콜리", PetGender.MALE, null, new BigDecimal("15.5"), true, true, null);
        given(userRepository.findById(userId)).willReturn(Optional.of(mockUser));
        given(placeRepository.findById(mockPlace.getId())).willReturn(Optional.of(mockPlace));
        given(petRepository.findById(pet.getId())).willReturn(Optional.of(pet));
        given(reviewRepository.save(any(Review.class))).willAnswer(invocation -> invocation.getArgument(0));

        ReviewResponseDto response = reviewService.createReview(userId, ReviewCreateRequestDto.builder()
                .placeId(mockPlace.getId()).rating(5).content("같이 갔어요")
                .visit(ReviewVisitRequestDto.builder().petId(pet.getId()).build())
                .build());

        assertThat(response.getVisit().petSize()).isEqualTo("MEDIUM");
        assertThat(response.getVisit().petWeightKg()).isEqualByComparingTo("15.5");
        assertThat(response.getVisit().indoor()).isEqualTo("UNKNOWN");
    }

    @Test
    @DisplayName("같이 다녀왔어요: 남의 반려동물이면 반려동물을 찾을 수 없음 (TSK-BE-044)")
    void createReview_WithOthersPet_ThrowsPetNotFound() {
        UUID userId = mockUser.getId();
        Pet othersPet = Pet.create(otherUser, "나비", "코숏", PetGender.FEMALE, null, new BigDecimal("4.0"), false, true, null);
        given(userRepository.findById(userId)).willReturn(Optional.of(mockUser));
        given(placeRepository.findById(mockPlace.getId())).willReturn(Optional.of(mockPlace));
        given(petRepository.findById(othersPet.getId())).willReturn(Optional.of(othersPet));

        assertThatThrownBy(() -> reviewService.createReview(userId, ReviewCreateRequestDto.builder()
                .placeId(mockPlace.getId()).rating(5).content("같이 갔어요")
                .visit(ReviewVisitRequestDto.builder().petId(othersPet.getId()).indoor(VisitIndoor.YES).build())
                .build()))
                .isInstanceOf(PetNotFoundException.class);
    }

    @Test
    @DisplayName("리뷰 수정: visit을 생략하면 기록 유지, removeVisit이면 지움, 둘을 함께 주면 거절 (TSK-BE-044)")
    void updateReview_VisitKeepRemoveAndConflict() {
        UUID userId = mockUser.getId();
        Pet pet = Pet.create(mockUser, "초코", "푸들", PetGender.MALE, null, new BigDecimal("5.0"), true, true, null);
        Review review = Review.create(mockUser, mockPlace, 4, "좋아요", null);
        review.recordVisit(ReviewVisit.of(pet, VisitIndoor.YES));
        given(reviewRepository.findById(review.getId())).willReturn(Optional.of(review));
        given(placeRepository.findById(mockPlace.getId())).willReturn(Optional.of(mockPlace));
        given(reviewRepository.averageRatingByPlaceId(mockPlace.getId())).willReturn(5.0);
        given(reviewRepository.countByPlaceId(mockPlace.getId())).willReturn(1L);

        ReviewResponseDto kept = reviewService.updateReview(userId, review.getId(),
                ReviewUpdateRequestDto.builder().rating(5).content("또 좋아요").build());
        assertThat(kept.getVisit().indoor()).isEqualTo("YES");

        assertThatThrownBy(() -> reviewService.updateReview(userId, review.getId(), ReviewUpdateRequestDto.builder()
                .rating(5).content("또 좋아요").removeVisit(true)
                .visit(ReviewVisitRequestDto.builder().petId(pet.getId()).build()).build()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(review.getVisit()).isNotNull();

        ReviewResponseDto removed = reviewService.updateReview(userId, review.getId(),
                ReviewUpdateRequestDto.builder().rating(5).content("또 좋아요").removeVisit(true).build());
        assertThat(removed.getVisit()).isNull();
    }
}
