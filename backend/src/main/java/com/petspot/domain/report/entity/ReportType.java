package com.petspot.domain.report.entity;

/**
 * 정보 수정 제보 종류 (TSK-BE-045)
 * POLICY: 동반 조건 (허용 크기·최대 체중·실내·야외·목줄 프리존)
 * INFO: 연락처·운영시간
 * CLOSED: 폐업·동반 중단
 */
public enum ReportType {
    POLICY,
    INFO,
    CLOSED
}
