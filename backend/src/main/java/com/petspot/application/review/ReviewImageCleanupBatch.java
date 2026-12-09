package com.petspot.application.review;

import com.petspot.domain.review.repository.ReviewRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 쓰이지 않는 리뷰 사진 파일 정리 (TSK-BE-040).
 *
 * <p>리뷰를 지우거나 사진을 바꾸면 이전 파일이 남고, 사진만 올리고 리뷰를 저장하지 않아도 파일이 남는다.
 * 매일 새벽 삭제되지 않은 리뷰가 쓰지 않는 파일을 지운다. 올리는 중인 사진을 지우지 않도록 하루 지난 파일만 지운다.
 * 일정은 {@code app.review-image-cleanup-cron}, {@code "-"}로 두면 실행하지 않는다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReviewImageCleanupBatch {

    static final Duration GRACE = Duration.ofDays(1);

    private final ReviewRepository reviewRepository;
    private final ReviewImageService reviewImageService;

    @Scheduled(cron = "${app.review-image-cleanup-cron:0 30 4 * * *}", zone = "Asia/Seoul")
    public void run() {
        Set<String> used = reviewRepository.findByDeletedFalseAndImageUrlIsNotNull().stream()
                .map(ReviewRepository.ImageUrlOnly::getImageUrl)
                .collect(Collectors.toSet());
        int deleted = reviewImageService.deleteUnused(used, Instant.now().minus(GRACE));
        log.info("[REVIEW IMAGE CLEANUP] used: {}, deleted files: {}", used.size(), deleted);
    }
}
