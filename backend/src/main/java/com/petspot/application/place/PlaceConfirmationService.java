package com.petspot.application.place;

import com.petspot.api.place.dto.PlaceConfirmationResponseDto;
import com.petspot.domain.place.dto.PlaceFreshness;
import com.petspot.domain.place.entity.Place;
import com.petspot.domain.place.entity.PlaceConfirmation;
import com.petspot.domain.place.repository.PlaceConfirmationRepository;
import com.petspot.domain.place.repository.PlaceRepository;
import com.petspot.domain.user.entity.User;
import com.petspot.domain.user.entity.UserStatus;
import com.petspot.domain.user.repository.UserRepository;
import com.petspot.global.error.exception.ConfirmDailyLimitException;
import com.petspot.global.error.exception.PlaceNotFoundException;
import com.petspot.global.error.exception.UserNotFoundException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.UUID;

/**
 * "아직 그대로예요" 확인 (TSK-BE-049). 장소의 방문자 확인일을 오늘로 바꾼다.
 * 한 회원이 한 장소에 하루(한국 날짜) 한 번 — 같은 날 다시 누르면 바꾸지 않고 지금 값을 돌려준다. 하루 {@value #DAILY_LIMIT}곳까지.
 * 달라졌으면 확인이 아니라 정보 수정 제보(TSK-BE-045)로 보낸다(화면에서).
 */
@Slf4j
@Service
public class PlaceConfirmationService {

    public static final int DAILY_LIMIT = 30;
    private static final ZoneId KST = ZoneId.of("Asia/Seoul");

    private final PlaceConfirmationRepository confirmationRepository;
    private final PlaceRepository placeRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    @Autowired
    public PlaceConfirmationService(PlaceConfirmationRepository confirmationRepository, PlaceRepository placeRepository,
                                    UserRepository userRepository) {
        this(confirmationRepository, placeRepository, userRepository, Clock.system(KST));
    }

    PlaceConfirmationService(PlaceConfirmationRepository confirmationRepository, PlaceRepository placeRepository,
                             UserRepository userRepository, Clock clock) {
        this.confirmationRepository = confirmationRepository;
        this.placeRepository = placeRepository;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    @Transactional
    public PlaceConfirmationResponseDto confirm(UUID userId, UUID placeId) {
        User user = userRepository.findById(userId)
                .filter(u -> u.getStatus() == UserStatus.ACTIVE)
                .orElseThrow(UserNotFoundException::new);
        Place place = placeRepository.findById(placeId)
                .filter(p -> p.getHiddenAt() == null && p.getAdminHiddenAt() == null)
                .orElseThrow(PlaceNotFoundException::new);

        ZonedDateTime now = ZonedDateTime.now(clock);
        LocalDate today = now.withZoneSameInstant(KST).toLocalDate();
        if (confirmationRepository.existsByUserIdAndPlaceIdAndConfirmedOn(userId, placeId, today)) {
            return response(place, now, true);
        }
        if (confirmationRepository.countByUserIdAndConfirmedOn(userId, today) >= DAILY_LIMIT) {
            throw new ConfirmDailyLimitException();
        }
        try {
            confirmationRepository.saveAndFlush(PlaceConfirmation.of(place, user, today));
        } catch (DataIntegrityViolationException e) {
            // 같은 장소를 동시에 두 번 누른 경우: 유니크 제약이 막는다. 먼저 들어간 확인이 이미 날짜를 바꿨다
            return response(place, now, true);
        }
        place.markConfirmed(now);
        log.info("[PLACE CONFIRM] userId={} placeId={}", userId, placeId);
        return response(place, now, false);
    }

    private static PlaceConfirmationResponseDto response(Place place, ZonedDateTime now, boolean already) {
        ZonedDateTime lastCheckedAt = PlaceFreshness.lastCheckedAt(place.getPublicDataModifiedAt(), place.getLastConfirmedAt());
        return new PlaceConfirmationResponseDto(
                lastCheckedAt,
                PlaceFreshness.lastCheckedBy(place.getPublicDataModifiedAt(), place.getLastConfirmedAt()),
                PlaceFreshness.isStale(lastCheckedAt, now),
                already);
    }
}
