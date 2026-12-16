package com.petspot.global.error.exception;

import com.petspot.global.error.ErrorCode;

/**
 * 이미 승인·거절한 제보를 다시 처리 (409) (TSK-BE-046). HTTP 상태와 메시지는 {@link ErrorCode#REPORT_ALREADY_PROCESSED}.
 */
public class ReportAlreadyProcessedException extends BusinessException {

    public ReportAlreadyProcessedException() {
        super(ErrorCode.REPORT_ALREADY_PROCESSED);
    }
}
