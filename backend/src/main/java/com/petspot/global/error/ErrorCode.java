package com.petspot.global.error;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * 비즈니스 오류 코드 정의
 * 각 오류 코드는 HTTP 상태 코드와 기본 응답 메시지를 함께 보유한다.
 */
@Getter
public enum ErrorCode {

    // ===== 공통 (COMMON) =====
    INVALID_INPUT_VALUE("COMMON_400", HttpStatus.BAD_REQUEST, "유효하지 않은 요청입니다."),
    INTERNAL_SERVER_ERROR("COMMON_500", HttpStatus.INTERNAL_SERVER_ERROR, "서버 내부 오류가 발생했습니다."),

    // ===== 인증/인가 (AUTH) =====
    DUPLICATE_EMAIL("AUTH_001", HttpStatus.CONFLICT, "이미 사용 중인 이메일입니다."),
    INVALID_CREDENTIALS("AUTH_002", HttpStatus.UNAUTHORIZED, "이메일 또는 비밀번호가 올바르지 않습니다."),
    UNAUTHENTICATED("AUTH_003", HttpStatus.UNAUTHORIZED, "인증이 필요한 요청입니다."),
    // 임시 비밀번호로 로그인한 사용자가 비밀번호 변경 전 다른 인증 API를 호출한 경우 (PasswordChangeRequiredInterceptor)
    PASSWORD_CHANGE_REQUIRED("AUTH_004", HttpStatus.FORBIDDEN, "비밀번호 변경이 필요합니다. 먼저 비밀번호를 변경해주세요."),
    // 비밀번호 재설정 링크가 없거나 만료·사용됨 (TSK-SEC-003)
    INVALID_PASSWORD_RESET_TOKEN("AUTH_005", HttpStatus.BAD_REQUEST, "비밀번호 재설정 링크가 만료되었거나 이미 사용되었습니다. 비밀번호 찾기를 다시 요청해주세요."),
    // 관리자 API를 일반 회원이 부름 (TSK-BE-046)
    ADMIN_ONLY("AUTH_006", HttpStatus.FORBIDDEN, "관리자만 쓸 수 있습니다."),
    // 갱신 토큰이 없거나 만료·폐기, 비밀번호 변경·탈퇴로 쓸 수 없음 (TSK-BE-048)
    INVALID_REFRESH_TOKEN("AUTH_007", HttpStatus.UNAUTHORIZED, "로그인이 만료되었습니다. 다시 로그인해주세요."),

    // ===== 회원 (USER) =====
    USER_NOT_FOUND("USER_001", HttpStatus.NOT_FOUND, "사용자를 찾을 수 없습니다."),
    DUPLICATE_NICKNAME("USER_002", HttpStatus.CONFLICT, "이미 사용 중인 닉네임입니다."),

    // ===== 반려동물 (PET) =====
    PET_NOT_FOUND("PET_001", HttpStatus.NOT_FOUND, "반려동물을 찾을 수 없습니다."),
    PET_ACCESS_DENIED("PET_002", HttpStatus.FORBIDDEN, "해당 반려동물 정보에 접근할 권한이 없습니다."),

    // ===== 장소 (PLACE) =====
    PLACE_NOT_FOUND("PLACE_001", HttpStatus.NOT_FOUND, "장소를 찾을 수 없습니다."),
    CONFIRM_DAILY_LIMIT("PLACE_002", HttpStatus.TOO_MANY_REQUESTS, "정보 확인은 하루 30곳까지 할 수 있어요. 내일 다시 눌러 주세요."),

    // ===== 지역 모음 (AREA, TSK-BE-051) =====
    AREA_NOT_FOUND("AREA_001", HttpStatus.NOT_FOUND, "이 지역에는 아직 모은 장소가 없어요."),

    // ===== 리뷰 (REVIEW) =====
    REVIEW_NOT_FOUND("REVIEW_001", HttpStatus.NOT_FOUND, "리뷰를 찾을 수 없습니다."),
    DUPLICATE_REVIEW("REVIEW_002", HttpStatus.CONFLICT, "이미 이 장소에 리뷰를 작성하셨습니다."),
    REVIEW_ACCESS_DENIED("REVIEW_003", HttpStatus.FORBIDDEN, "해당 리뷰를 수정 또는 삭제할 권한이 없습니다."),
    // 리뷰 사진 (리뷰 사진 1장 첨부)
    INVALID_REVIEW_IMAGE("REVIEW_004", HttpStatus.BAD_REQUEST, "사진은 JPG·PNG 이미지만 올릴 수 있습니다."),
    REVIEW_IMAGE_TOO_LARGE("REVIEW_005", HttpStatus.PAYLOAD_TOO_LARGE, "사진은 10MB 이하만 올릴 수 있습니다."),
    REVIEW_IMAGE_NOT_FOUND("REVIEW_006", HttpStatus.NOT_FOUND, "사진을 찾을 수 없습니다."),

    // ===== 즐겨찾기 (FAVORITE) =====
    FAVORITE_NOT_FOUND("FAVORITE_001", HttpStatus.NOT_FOUND, "즐겨찾기 항목을 찾을 수 없습니다."),
    DUPLICATE_FAVORITE("FAVORITE_002", HttpStatus.CONFLICT, "이미 즐겨찾기에 등록된 장소입니다."),

    // ===== 정보 수정 제보 (REPORT, TSK-BE-045) =====
    DUPLICATE_PENDING_REPORT("REPORT_001", HttpStatus.CONFLICT, "이 장소에 보내신 제보를 아직 확인하고 있어요. 처리된 뒤에 다시 보내 주세요."),
    REPORT_DAILY_LIMIT("REPORT_002", HttpStatus.TOO_MANY_REQUESTS, "제보는 하루 10건까지 보낼 수 있어요. 내일 다시 보내 주세요."),
    REPORT_NOT_FOUND("REPORT_003", HttpStatus.NOT_FOUND, "제보를 찾을 수 없습니다."),
    REPORT_ALREADY_PROCESSED("REPORT_004", HttpStatus.CONFLICT, "이미 처리한 제보입니다."),

    // ===== 산책 지수 (WALK) =====
    // 기상청·에어코리아를 모두 받지 못함 (TSK-BE-042). 홈은 이 응답이면 산책 지수 카드를 숨긴다
    WALK_INDEX_UNAVAILABLE("WALK_001", HttpStatus.SERVICE_UNAVAILABLE, "지금은 산책 지수를 불러올 수 없습니다. 잠시 후 다시 시도해주세요."),

    // ===== 외부 연동 (EXTERNAL) =====
    EXTERNAL_API_ERROR("EXTERNAL_001", HttpStatus.BAD_GATEWAY, "외부 API 연동 중 오류가 발생했습니다.");

    private final String code;
    private final HttpStatus status;
    private final String message;

    ErrorCode(String code, HttpStatus status, String message) {
        this.code = code;
        this.status = status;
        this.message = message;
    }
}
