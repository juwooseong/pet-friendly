package com.petspot.global.error.exception;

import com.petspot.global.error.ErrorCode;

/**
 * 없는 제보 (404) (TSK-BE-046). HTTP 상태와 메시지는 {@link ErrorCode#REPORT_NOT_FOUND}.
 */
public class ReportNotFoundException extends BusinessException {

    public ReportNotFoundException() {
        super(ErrorCode.REPORT_NOT_FOUND);
    }
}
