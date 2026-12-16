package com.petspot.domain.report.entity;

/** 제보 처리 상태: 대기·승인(장소에 반영)·거절 */
public enum ReportStatus {
    PENDING,
    APPROVED,
    REJECTED
}
