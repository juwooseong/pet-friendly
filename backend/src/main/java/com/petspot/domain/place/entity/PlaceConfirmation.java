package com.petspot.domain.place.entity;

import com.petspot.domain.user.entity.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.UUID;

/**
 * "아직 그대로예요" 확인 (TSK-BE-049). 한 회원이 한 장소에 하루(한국 날짜) 한 번.
 */
@Entity
@Table(name = "place_confirmations")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PlaceConfirmation {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "place_id", nullable = false)
    private Place place;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "confirmed_on", nullable = false)
    private LocalDate confirmedOn;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private ZonedDateTime createdAt;

    private PlaceConfirmation(Place place, User user, LocalDate confirmedOn) {
        this.id = UUID.randomUUID();
        this.place = place;
        this.user = user;
        this.confirmedOn = confirmedOn;
    }

    public static PlaceConfirmation of(Place place, User user, LocalDate confirmedOn) {
        return new PlaceConfirmation(place, user, confirmedOn);
    }
}
