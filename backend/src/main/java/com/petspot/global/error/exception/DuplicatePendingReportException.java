package com.petspot.global.error.exception;

import com.petspot.global.error.ErrorCode;

/**
 * 같은 장소에 대기 중인 내 제보가 이미 있음 (409) (TSK-BE-045). HTTP 상태와 메시지는 {@link ErrorCode#DUPLICATE_PENDING_REPORT}.
 */
public class DuplicatePendingReportException extends BusinessException {

    public DuplicatePendingReportException() {
        super(ErrorCode.DUPLICATE_PENDING_REPORT);
    }
}
