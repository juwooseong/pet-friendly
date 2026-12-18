package com.petspot.application.report;

import com.petspot.api.report.dto.AdminReportResponseDto;
import com.petspot.api.report.dto.ReportApproveRequestDto;
import com.petspot.domain.place.entity.Place;
import com.petspot.domain.report.entity.PlaceReport;
import com.petspot.domain.report.entity.ReportStatus;
import com.petspot.domain.report.repository.PlaceReportRepository;
import com.petspot.global.dto.PageResponse;
import com.petspot.global.error.exception.ReportNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZonedDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * 관리자 제보 처리 (TSK-BE-046, ADR-018). 승인한 제보만 장소에 반영하고, 반영한 값은 공공데이터 동기화가 덮어쓰지 않는다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminReportService {

    public static final int MAX_PAGE_SIZE = 100;

    private final PlaceReportRepository placeReportRepository;

    /**
     * 상태별 목록. 대기 중은 오래된 것부터(먼저 온 제보부터 처리), 처리된 것은 최근 처리한 것부터.
     * 대기 수는 status=PENDING 응답의 totalElements.
     */
    @Transactional(readOnly = true)
    public PageResponse<AdminReportResponseDto> list(ReportStatus status, int page, int size) {
        Sort sort = status == ReportStatus.PENDING
                ? Sort.by(Sort.Direction.ASC, "createdAt")
                : Sort.by(Sort.Direction.DESC, "processedAt");
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE), sort.and(Sort.by("id")));
        return PageResponse.from(placeReportRepository.findAllByStatus(status, pageable).map(AdminReportResponseDto::from));
    }

    /**
     * 승인: 제보 값(또는 관리자가 고친 값)을 장소에 반영하고 바뀐 칸의 이전 값·새 값을 제보에 남긴다.
     * <ul>
     *   <li>POLICY: 준 칸만 바꾸고 정책 출처를 ADMIN으로 (TourAPI·문화정보원 동기화가 덮어쓰지 않음)</li>
     *   <li>INFO: 전화·운영시간을 바꾸고 그 칸을 잠금 (동기화가 덮어쓰지 않음)</li>
     *   <li>CLOSED: 장소를 숨기고 "관리자가 숨김"으로 표시 (동기화가 되살리지 않음)</li>
     * </ul>
     */
    @Transactional
    public AdminReportResponseDto approve(UUID adminId, UUID reportId, ReportApproveRequestDto request) {
        PlaceReport report = placeReportRepository.findByIdForUpdate(reportId).orElseThrow(ReportNotFoundException::new);
        report.ensurePending();
        Place place = report.getPlace();
        ZonedDateTime now = ZonedDateTime.now();
        Map<String, Object> values = valuesToApply(report, place, request);
        Map<String, Map<String, Object>> changes = switch (report.getType()) {
            case POLICY -> place.applyAdminPolicy(values);
            case INFO -> place.applyAdminInfo(values);
            case CLOSED -> place.hideByAdmin(now);
        };
        report.approve(adminId, changes, now);
        // 반영된 제보는 방문자가 정보를 확인한 것으로 본다 (TSK-BE-049)
        place.markConfirmed(now);
        log.info("[REPORT APPROVED] reportId={} placeId={} type={} by adminId={} changes={}",
                reportId, place.getId(), report.getType(), adminId, changes.keySet());
        return AdminReportResponseDto.from(report);
    }

    /** 거절: 장소는 바꾸지 않고 사유를 남긴다 */
    @Transactional
    public AdminReportResponseDto reject(UUID adminId, UUID reportId, String reason) {
        PlaceReport report = placeReportRepository.findByIdForUpdate(reportId).orElseThrow(ReportNotFoundException::new);
        report.reject(adminId, reason, ZonedDateTime.now());
        log.info("[REPORT REJECTED] reportId={} by adminId={}", reportId, adminId);
        return AdminReportResponseDto.from(report);
    }

    /** 관리자가 고친 값이 있으면 그 값을(제보와 같은 규칙으로 검사), 없으면 제보 값 그대로 */
    private Map<String, Object> valuesToApply(PlaceReport report, Place place, ReportApproveRequestDto request) {
        boolean edited = request != null && switch (report.getType()) {
            case POLICY -> request.getPolicy() != null;
            case INFO -> request.getInfo() != null;
            case CLOSED -> false;
        };
        if (!edited) {
            return report.getProposed();
        }
        return ReportProposals.of(report.getType(), place, request.getPolicy(), request.getInfo());
    }
}
