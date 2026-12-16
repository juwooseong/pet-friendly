package com.petspot.application.report;

import com.petspot.api.report.dto.InfoProposalDto;
import com.petspot.api.report.dto.PlaceReportCreateRequestDto;
import com.petspot.api.report.dto.PlaceReportResponseDto;
import com.petspot.api.report.dto.PolicyProposalDto;
import com.petspot.domain.pet.entity.PetSizeCategory;
import com.petspot.domain.place.entity.Place;
import com.petspot.domain.place.repository.PlaceRepository;
import com.petspot.domain.place.repository.PlaceRepositoryImpl;
import com.petspot.domain.report.entity.PlaceReport;
import com.petspot.domain.report.entity.ReportStatus;
import com.petspot.domain.report.entity.ReportType;
import com.petspot.domain.report.repository.PlaceReportRepository;
import com.petspot.domain.user.entity.User;
import com.petspot.domain.user.entity.UserStatus;
import com.petspot.domain.user.repository.UserRepository;
import com.petspot.global.error.exception.DuplicatePendingReportException;
import com.petspot.global.error.exception.PlaceNotFoundException;
import com.petspot.global.error.exception.ReportDailyLimitException;
import com.petspot.global.error.exception.UserNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 장소 정보 수정 제보 (TSK-BE-045, ADR-018). 제보는 대기 상태로만 저장하고 장소는 바꾸지 않는다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PlaceReportService {

    /** 한 사람이 하루(한국 시간 0시부터)에 보낼 수 있는 제보 수 */
    public static final int DAILY_LIMIT = 10;
    private static final ZoneId KST = ZoneId.of("Asia/Seoul");

    private final PlaceReportRepository placeReportRepository;
    private final PlaceRepository placeRepository;
    private final UserRepository userRepository;
    private final Clock clock = Clock.system(KST);

    @Transactional
    public PlaceReportResponseDto submit(UUID userId, UUID placeId, PlaceReportCreateRequestDto request) {
        User user = userRepository.findById(userId)
                .filter(u -> u.getStatus() == UserStatus.ACTIVE)
                .orElseThrow(UserNotFoundException::new);
        Place place = placeRepository.findById(placeId).orElseThrow(PlaceNotFoundException::new);

        Map<String, Object> proposed = proposedValues(place, request);

        if (placeReportRepository.existsByUserIdAndPlaceIdAndStatus(userId, placeId, ReportStatus.PENDING)) {
            throw new DuplicatePendingReportException();
        }
        ZonedDateTime startOfToday = ZonedDateTime.now(clock).toLocalDate().atStartOfDay(KST);
        if (placeReportRepository.countByUserIdAndCreatedAtGreaterThanEqual(userId, startOfToday) >= DAILY_LIMIT) {
            throw new ReportDailyLimitException();
        }

        PlaceReport report;
        try {
            report = placeReportRepository.saveAndFlush(
                    PlaceReport.submit(place, user, request.getType(), proposed, request.getDescription()));
        } catch (DataIntegrityViolationException e) {
            // 같은 장소에 동시에 두 번 보낸 경우: 대기 제보 1건 부분 유니크 인덱스가 막는다
            throw new DuplicatePendingReportException();
        }
        log.info("[PLACE REPORT] userId={} placeId={} type={} reportId={}", userId, placeId, request.getType(), report.getId());
        return PlaceReportResponseDto.from(report);
    }

    @Transactional(readOnly = true)
    public List<PlaceReportResponseDto> getMyReports(UUID userId) {
        return placeReportRepository.findAllByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(PlaceReportResponseDto::from)
                .toList();
    }

    /**
     * 종류에 맞는 제보 값만 꺼낸다. 값이 하나도 없으면 거절한다. 동물병원·미용은 동반 조건 제보를 받지 않는다.
     */
    private Map<String, Object> proposedValues(Place place, PlaceReportCreateRequestDto request) {
        ReportType type = request.getType();
        if (type == ReportType.POLICY && PlaceRepositoryImpl.SERVICE_CATEGORIES.contains(place.getCategory())) {
            throw new IllegalArgumentException("동물병원·미용은 연락처·운영시간 또는 폐업만 제보할 수 있어요.");
        }
        Map<String, Object> values = new LinkedHashMap<>();
        switch (type) {
            case POLICY -> putPolicy(values, request.getPolicy());
            case INFO -> putInfo(values, request.getInfo());
            case CLOSED -> { /* 값 없이 설명만 */ }
        }
        if (type != ReportType.CLOSED && values.isEmpty()) {
            throw new IllegalArgumentException("바뀐 정보를 하나 이상 적어 주세요.");
        }
        return values;
    }

    private void putPolicy(Map<String, Object> values, PolicyProposalDto policy) {
        if (policy == null) {
            return;
        }
        if (policy.getAllowedSizes() != null) {
            if (policy.getAllowedSizes().isEmpty() || policy.getAllowedSizes().stream().anyMatch(java.util.Objects::isNull)) {
                throw new IllegalArgumentException("허용 크기를 하나 이상 골라 주세요. 동반을 받지 않게 됐다면 폐업·동반 중단으로 제보해 주세요.");
            }
            // 크기 순서대로, 중복 없이
            values.put("allowedSizes", policy.getAllowedSizes().stream().distinct().sorted().map(PetSizeCategory::name).toList());
        }
        if (policy.getMaxWeightKg() != null) {
            values.put("maxWeightKg", policy.getMaxWeightKg());
        }
        if (policy.getIndoorAllowed() != null) {
            values.put("indoorAllowed", policy.getIndoorAllowed());
        }
        if (policy.getOutdoorAllowed() != null) {
            values.put("outdoorAllowed", policy.getOutdoorAllowed());
        }
        if (policy.getLeashFreeZone() != null) {
            values.put("leashFreeZone", policy.getLeashFreeZone());
        }
    }

    private void putInfo(Map<String, Object> values, InfoProposalDto info) {
        if (info == null) {
            return;
        }
        if (info.getPhone() != null && !info.getPhone().isBlank()) {
            values.put("phone", info.getPhone().strip());
        }
        if (info.getOperatingHours() != null && !info.getOperatingHours().isBlank()) {
            values.put("operatingHours", info.getOperatingHours().strip());
        }
    }
}
