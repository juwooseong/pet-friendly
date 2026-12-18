package com.petspot.global.error.exception;

import com.petspot.global.error.ErrorCode;

/** 없는 지역·유형 주소이거나 장소가 하나도 없는 지역 모음 (404, TSK-BE-051) */
public class AreaNotFoundException extends BusinessException {

    public AreaNotFoundException() {
        super(ErrorCode.AREA_NOT_FOUND);
    }
}
