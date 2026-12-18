package com.petspot.global.error.exception;

import com.petspot.global.error.ErrorCode;

/** "아직 그대로예요" 확인 하루 상한 (TSK-BE-049) */
public class ConfirmDailyLimitException extends BusinessException {

    public ConfirmDailyLimitException() {
        super(ErrorCode.CONFIRM_DAILY_LIMIT);
    }
}
