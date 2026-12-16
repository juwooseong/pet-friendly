package com.petspot.domain.report.entity;

import com.petspot.domain.place.entity.Place;
import com.petspot.domain.user.entity.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.ZonedDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 장소 정보 수정 제보 (TSK-BE-045, ADR-018). 관리자가 승인하기 전에는 장소를 바꾸지 않는다.
 */
@Entity
@Table(name = "place_reports")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PlaceReport {

    public static final int DESCRIPTION_MAX_LENGTH = 500;

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "place_id", nullable = false)
    private Place place;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 20)
    private ReportType type;

    /** 제보한 값. 바꾸자는 칸만 담는다 (CLOSED는 빈 객체) */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "proposed", nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> proposed;

    @Column(name = "description", length = DESCRIPTION_MAX_LENGTH)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ReportStatus status;

    @Column(name = "processed_by")
    private UUID processedBy;

    @Column(name = "processed_at")
    private ZonedDateTime processedAt;

    @Column(name = "reject_reason", length = 500)
    private String rejectReason;

    /** 승인으로 바뀐 칸의 이전 값·새 값 (되돌리기용, TSK-BE-046) */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "applied_changes", columnDefinition = "jsonb")
    private Map<String, Map<String, Object>> appliedChanges;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private ZonedDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private ZonedDateTime updatedAt;

    private PlaceReport(Place place, User user, ReportType type, Map<String, Object> proposed, String description) {
        if (description != null && description.length() > DESCRIPTION_MAX_LENGTH) {
            throw new IllegalArgumentException("설명은 " + DESCRIPTION_MAX_LENGTH + "자 이하로 적어 주세요.");
        }
        this.id = UUID.randomUUID();
        this.place = place;
        this.user = user;
        this.type = type;
        this.proposed = new LinkedHashMap<>(proposed);
        this.description = description == null || description.isBlank() ? null : description.strip();
        this.status = ReportStatus.PENDING;
    }

    /** 대기 상태의 새 제보 */
    public static PlaceReport submit(Place place, User user, ReportType type, Map<String, Object> proposed, String description) {
        return new PlaceReport(place, user, type, proposed, description);
    }

    /** 승인: 장소에 반영한 결과(바뀐 칸의 이전 값·새 값)를 남긴다 */
    public void approve(UUID adminId, Map<String, Map<String, Object>> appliedChanges, ZonedDateTime now) {
        ensurePending();
        this.status = ReportStatus.APPROVED;
        this.processedBy = adminId;
        this.processedAt = now;
        this.appliedChanges = new LinkedHashMap<>(appliedChanges);
    }

    /** 거절: 장소는 바꾸지 않고 사유를 남긴다 (제보자에게 보인다) */
    public void reject(UUID adminId, String reason, ZonedDateTime now) {
        ensurePending();
        if (reason == null || reason.isBlank() || reason.length() > 500) {
            throw new IllegalArgumentException("반영하지 않는 이유를 500자 이하로 적어 주세요.");
        }
        this.status = ReportStatus.REJECTED;
        this.processedBy = adminId;
        this.processedAt = now;
        this.rejectReason = reason.strip();
    }

    /** 대기 중이 아니면(이미 승인·거절) 409 */
    public void ensurePending() {
        if (this.status != ReportStatus.PENDING) {
            throw new com.petspot.global.error.exception.ReportAlreadyProcessedException();
        }
    }
}
