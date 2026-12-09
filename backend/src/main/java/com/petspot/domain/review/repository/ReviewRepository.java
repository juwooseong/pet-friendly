package com.petspot.domain.review.repository;

import com.petspot.domain.review.entity.Review;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * 리뷰 Spring Data JPA Repository
 */
@Repository
public interface ReviewRepository extends JpaRepository<Review, UUID> {

    /**
     * 특정 장소의 삭제되지 않은 모든 리뷰 목록 조회
     */
    List<Review> findAllByPlaceIdAndDeletedFalse(UUID placeId);

    /**
     * 특정 사용자의 삭제되지 않은 모든 리뷰 목록 조회
     */
    List<Review> findAllByUserIdAndDeletedFalse(UUID userId);

    /**
     * 특정 사용자의 삭제되지 않은 리뷰 총 개수 조회
     */
    long countByUserIdAndDeletedFalse(UUID userId);

    /**
     * 특정 사용자가 특정 장소에 작성한 삭제되지 않은 리뷰 단건 조회
     */
    Optional<Review> findByUserIdAndPlaceIdAndDeletedFalse(UUID userId, UUID placeId);

    /**
     * 특정 사용자가 특정 장소에 삭제되지 않은 리뷰를 이미 작성했는지 확인
     */
    boolean existsByUserIdAndPlaceIdAndDeletedFalse(UUID userId, UUID placeId);

    /**
     * 특정 장소의 삭제되지 않은 리뷰 총 개수 조회
     */
    long countByPlaceIdAndDeletedFalse(UUID placeId);

    /**
     * 특정 장소의 삭제되지 않은 리뷰 평균 평점 계산 (Double 반환)
     */
    @Query("SELECT AVG(r.rating) FROM Review r WHERE r.place.id = :placeId AND r.deleted = false")
    Double averageRatingByPlaceId(@Param("placeId") UUID placeId);

    /**
     * 여러 장소의 리뷰 사진 [장소 ID, 사진 URL] 목록. 삭제되지 않은 리뷰만, 장소와 관계없이 최신 작성순 (TSK-BE-039)
     */
    @Query("SELECT r.place.id, r.imageUrl FROM Review r "
            + "WHERE r.place.id IN :placeIds AND r.deleted = false AND r.imageUrl IS NOT NULL AND r.imageUrl <> '' "
            + "ORDER BY r.createdAt DESC, r.id DESC")
    List<Object[]> findImageUrlsByPlaceIdsLatestFirst(@Param("placeIds") java.util.Collection<UUID> placeIds);

    /**
     * 삭제되지 않은 리뷰의 사진 주소 (사진 파일 정리용, TSK-BE-040)
     */
    List<ImageUrlOnly> findByDeletedFalseAndImageUrlIsNotNull();

    interface ImageUrlOnly {
        String getImageUrl();
    }

    // 사용자/서비스 편의 메서드 래퍼
    default List<Review> findAllByPlaceId(UUID placeId) {
        return findAllByPlaceIdAndDeletedFalse(placeId);
    }

    default List<Review> findAllByUserId(UUID userId) {
        return findAllByUserIdAndDeletedFalse(userId);
    }

    default Optional<Review> findByUserIdAndPlaceId(UUID userId, UUID placeId) {
        return findByUserIdAndPlaceIdAndDeletedFalse(userId, placeId);
    }

    default boolean existsByUserIdAndPlaceId(UUID userId, UUID placeId) {
        return existsByUserIdAndPlaceIdAndDeletedFalse(userId, placeId);
    }

    default long countByPlaceId(UUID placeId) {
        return countByPlaceIdAndDeletedFalse(placeId);
    }
}
