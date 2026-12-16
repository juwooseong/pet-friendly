package com.petspot.application.place;

import com.petspot.application.review.ReviewPhotoFallbackService;
import com.petspot.domain.pet.entity.PetSizeCategory;
import com.petspot.domain.place.dto.PlaceSearchCondition;
import com.petspot.domain.place.dto.PlaceSearchResponseDto;
import com.petspot.domain.place.dto.PlaceVisitSummaryDto;
import com.petspot.domain.place.repository.PlaceRepository;
import com.petspot.domain.place.repository.PlaceRepositoryImpl;
import com.petspot.domain.review.repository.ReviewRepository;
import com.petspot.global.dto.PageResponse;
import com.petspot.global.error.exception.PlaceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 장소 검색 애플리케이션 서비스 (오케스트레이션 수행)
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PlaceQueryService {

    private final PlaceRepository placeRepository;
    private final ReviewPhotoFallbackService reviewPhotoFallbackService;
    private final ReviewRepository reviewRepository;

    /**
     * 반경 거리 및 복합 조건을 만족하는 장소 목록 검색 (기존 리스트 지원)
     */
    public List<PlaceSearchResponseDto> searchPlaces(PlaceSearchCondition condition) {
        List<PlaceSearchResponseDto> places = placeRepository.searchPlaces(condition);
        fillReviewPhotos(places);
        markVisitorSizeConfirmed(condition, places);
        return places;
    }

    /**
     * 반경 거리 및 복합 조건을 만족하는 장소 목록 검색 (Spring Pageable 페이징 지원)
     *
     * @param condition 검색 조건
     * @param pageable  페이징 정보
     * @return PageResponse 장소 검색 결과 래퍼
     */
    public PageResponse<PlaceSearchResponseDto> searchPlaces(PlaceSearchCondition condition, Pageable pageable) {
        log.info("[PLACE SEARCH REQUEST] Service query with Pageable: lat={}, lon={}, radiusKm={}, page={}, size={}",
                condition.getLatitude(), condition.getLongitude(), condition.getRadiusKm(),
                pageable.getPageNumber(), pageable.getPageSize());

        long startTime = System.currentTimeMillis();
        Page<PlaceSearchResponseDto> pageResult = placeRepository.searchPlaces(condition, pageable);
        fillReviewPhotos(pageResult.getContent());
        markVisitorSizeConfirmed(condition, pageResult.getContent());
        long elapsedTime = System.currentTimeMillis() - startTime;

        log.info("[PLACE SEARCH RESPONSE] Search completed. Page: {}, Size: {}, Total: {}, Execution time: {} ms",
                pageResult.getNumber(), pageResult.getSize(), pageResult.getTotalElements(), elapsedTime);

        return PageResponse.from(pageResult);
    }

    /**
     * 장소 ID로 상세 정보 단건 조회
     *
     * @param placeId 조회할 장소 ID
     * @return 장소 상세 정보 (검색 결과와 동일한 Projection DTO 재사용)
     * @throws PlaceNotFoundException 존재하지 않는 장소 ID인 경우
     */
    public PlaceSearchResponseDto getPlaceDetail(UUID placeId) {
        log.info("[PLACE DETAIL REQUEST] placeId={}", placeId);
        PlaceSearchResponseDto place = placeRepository.findPlaceDetail(placeId)
                .orElseThrow(() -> new PlaceNotFoundException());
        fillReviewPhotos(List.of(place));
        place.useVisitSummary(PlaceVisitSummaryDto.fromSizeRows(reviewRepository.summarizeVisitsBySize(placeId)));
        return place;
    }

    /**
     * 크기를 골라 검색했을 때, 공식 크기 정보가 없는(allowedSizes=null) 장소 중 그 크기의 같이 다녀왔어요 기록이 있는 곳에
     * "방문자 확인"을 붙인다 (TSK-BE-047, ADR-018). 공식 정보·정렬·"확인된 곳만 보기"는 건드리지 않는다.
     * 빈 목록([])은 "허용 크기 없음"이 확인된 공식 정보라 대상이 아니다.
     */
    private void markVisitorSizeConfirmed(PlaceSearchCondition condition, List<PlaceSearchResponseDto> places) {
        PetSizeCategory size = parseSize(condition.getSizeCategory());
        // 동물병원·미용은 크기 조건을 적용하지 않는다 (TSK-BE-041)
        boolean serviceCategory = condition.getCategory() != null && PlaceRepositoryImpl.SERVICE_CATEGORIES.contains(condition.getCategory());
        if (size == null || serviceCategory || places.isEmpty()) {
            return;
        }
        List<UUID> unverified = places.stream()
                .filter(p -> p.getAllowedSizes() == null)
                .map(PlaceSearchResponseDto::getId)
                .toList();
        if (unverified.isEmpty()) {
            return;
        }
        Set<UUID> visited = new HashSet<>(reviewRepository.findPlaceIdsWithVisitSize(unverified, size));
        places.stream().filter(p -> visited.contains(p.getId())).forEach(PlaceSearchResponseDto::markVisitorSizeConfirmed);
    }

    private static PetSizeCategory parseSize(String size) {
        if (size == null || size.isBlank()) {
            return null;
        }
        try {
            return PetSizeCategory.valueOf(size.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** 공식 사진이 없는 장소에 최신 리뷰 사진 (TSK-BE-039) */
    private void fillReviewPhotos(List<PlaceSearchResponseDto> places) {
        reviewPhotoFallbackService.fillMissing(places, PlaceSearchResponseDto::getId, PlaceSearchResponseDto::getImageUrl,
                (place, photo) -> place.useReviewPhoto(photo.imageUrl(), photo.thumbnailUrl()));
    }
}
