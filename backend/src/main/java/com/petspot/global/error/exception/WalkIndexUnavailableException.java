package com.petspot.global.error.exception;

import com.petspot.global.error.ErrorCode;

/** 날씨·미세먼지를 모두 받지 못해 산책 지수를 계산할 수 없음 (TSK-BE-042) */
public class WalkIndexUnavailableException extends BusinessException {

    public WalkIndexUnavailableException() {
        super(ErrorCode.WALK_INDEX_UNAVAILABLE);
    }
}
