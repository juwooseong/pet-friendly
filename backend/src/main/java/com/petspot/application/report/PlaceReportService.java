package com.petspot.application.report;

import com.petspot.api.report.dto.PlaceReportCreateRequestDto;
import com.petspot.api.report.dto.PlaceReportResponseDto;
import com.petspot.domain.place.entity.Place;
import com.petspot.domain.place.repository.PlaceRepository;
import com.petspot.domain.report.entity.PlaceReport;
import com.petspot.domain.report.entity.ReportStatus;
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

        Map<String, Object> proposed = ReportProposals.of(request.getType(), place, request.getPolicy(), request.getInfo());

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
}
