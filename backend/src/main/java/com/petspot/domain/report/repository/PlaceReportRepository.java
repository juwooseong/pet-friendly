package com.petspot.domain.report.repository;

import com.petspot.domain.report.entity.PlaceReport;
import com.petspot.domain.report.entity.ReportStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.ZonedDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 장소 정보 수정 제보 Repository (TSK-BE-045)
 */
public interface PlaceReportRepository extends JpaRepository<PlaceReport, UUID> {

    /** 같은 장소에 내가 보낸 대기 중 제보가 있는지 */
    boolean existsByUserIdAndPlaceIdAndStatus(UUID userId, UUID placeId, ReportStatus status);

    /** 어느 시각 이후에 보낸 내 제보 수 (하루 제한) */
    long countByUserIdAndCreatedAtGreaterThanEqual(UUID userId, ZonedDateTime since);

    /** 내 제보 목록 (최신순, 장소 이름을 함께) */
    @EntityGraph(attributePaths = "place")
    List<PlaceReport> findAllByUserIdOrderByCreatedAtDesc(UUID userId);
}
