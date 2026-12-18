package com.petspot.domain.place.repository;

import com.petspot.domain.place.entity.PlaceConfirmation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.UUID;

public interface PlaceConfirmationRepository extends JpaRepository<PlaceConfirmation, UUID> {

    /** 오늘 이 장소를 이미 확인했는지 */
    boolean existsByUserIdAndPlaceIdAndConfirmedOn(UUID userId, UUID placeId, LocalDate confirmedOn);

    /** 오늘 확인한 장소 수 (하루 상한) */
    long countByUserIdAndConfirmedOn(UUID userId, LocalDate confirmedOn);
}
