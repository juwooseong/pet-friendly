package com.petspot.global.error.exception;

import com.petspot.global.error.ErrorCode;

/**
 * 갱신 토큰이 없거나, 만료·폐기되었거나, 비밀번호 변경·탈퇴로 더 쓸 수 없는 경우 (401, TSK-BE-048).
 * 어떤 이유인지는 구분해 알려 주지 않는다. 클라이언트는 다시 로그인시킨다.
 */
public class InvalidRefreshTokenException extends BusinessException {

    public InvalidRefreshTokenException() {
        super(ErrorCode.INVALID_REFRESH_TOKEN);
    }
}
