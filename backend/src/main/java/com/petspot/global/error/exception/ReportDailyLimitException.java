package com.petspot.global.error.exception;

import com.petspot.global.error.ErrorCode;

/**
 * 하루 제보 수 초과 (429) (TSK-BE-045). HTTP 상태와 메시지는 {@link ErrorCode#REPORT_DAILY_LIMIT}.
 */
public class ReportDailyLimitException extends BusinessException {

    public ReportDailyLimitException() {
        super(ErrorCode.REPORT_DAILY_LIMIT);
    }
}
