package com.petspot.application.review;

import com.petspot.domain.review.repository.ReviewRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 공식 사진이 없는 장소에 최신 리뷰 사진을 대신 보여 준다 (TSK-BE-039).
 * 장소 사진은 바꾸지 않고, 응답에만 "방문자 사진"(reviewImageUrl)으로 따로 담는다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReviewPhotoFallbackService {

    private final ReviewRepository reviewRepository;

    /** 방문자 사진 (원본·작은 사진) */
    public record ReviewPhoto(String imageUrl, String thumbnailUrl) {
    }

    /**
     * 장소별 최신 리뷰 사진 (삭제되지 않은 리뷰, 작성 시각 최신순). 사진 있는 리뷰가 없는 장소는 빠진다.
     */
    public Map<UUID, ReviewPhoto> latestPhotos(Collection<UUID> placeIds) {
        if (placeIds == null || placeIds.isEmpty()) {
            return Map.of();
        }
        Map<UUID, ReviewPhoto> result = new HashMap<>();
        for (Object[] row : reviewRepository.findImageUrlsByPlaceIdsLatestFirst(Set.copyOf(placeIds))) {
            UUID placeId = (UUID) row[0];
            String imageUrl = (String) row[1];
            result.putIfAbsent(placeId, new ReviewPhoto(imageUrl, ReviewImageService.thumbnailUrlOf(imageUrl)));
        }
        return result;
    }

    /**
     * 공식 사진이 없는 항목에만 방문자 사진을 채운다. 장소 ID가 같은 항목이 여러 개여도 모두 채운다.
     *
     * @param items       응답 항목 목록
     * @param placeId     항목의 장소 ID
     * @param officialUrl 항목의 공식 대표 사진 URL
     * @param apply       방문자 사진을 담는 방법
     */
    public <T> void fillMissing(List<T> items, Function<T, UUID> placeId, Function<T, String> officialUrl,
                                BiConsumer<T, ReviewPhoto> apply) {
        List<T> missing = items.stream()
                .filter(item -> isBlank(officialUrl.apply(item)))
                .toList();
        if (missing.isEmpty()) {
            return;
        }
        Map<UUID, ReviewPhoto> photos = latestPhotos(missing.stream().map(placeId).collect(Collectors.toSet()));
        for (T item : missing) {
            ReviewPhoto photo = photos.get(placeId.apply(item));
            if (photo != null) {
                apply.accept(item, photo);
            }
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
