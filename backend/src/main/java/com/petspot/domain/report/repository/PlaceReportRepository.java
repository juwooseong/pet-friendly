package com.petspot.domain.report.repository;

import com.petspot.domain.report.entity.PlaceReport;
import com.petspot.domain.report.entity.ReportStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;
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

    /** 관리자 목록: 상태별 (정렬은 Pageable로, 제보자·장소를 함께) (TSK-BE-046) */
    @EntityGraph(attributePaths = {"place", "user"})
    Page<PlaceReport> findAllByStatus(ReportStatus status, Pageable pageable);

    /** 승인·거절할 제보를 잠그고 가져온다 (두 관리자가 동시에 처리하지 않게) */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM PlaceReport r WHERE r.id = :id")
    Optional<PlaceReport> findByIdForUpdate(@org.springframework.data.repository.query.Param("id") UUID id);
}
