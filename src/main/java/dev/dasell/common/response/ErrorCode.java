package dev.dasell.common.response;

import lombok.Getter;

@Getter
public enum ErrorCode {
    INVALID_REQUEST("C001", "잘못된 요청입니다.", 400),
    INVALID_PARAMETER("C002", "유효하지 않은 파라미터입니다.", 400),
    VERIFICATION_INVALID("C4011", "인증 정보가 유효하지 않습니다.", 401),
    TOKEN_INVALID("C4013", "유효하지 않은 토큰입니다.", 401),
    ACCESS_DENIED("C403", "승인되지 않은 사용자입니다.", 403),
    USER_DATA_NOT_FOUND("C4041", "사용자를 찾을 수 없습니다.", 404),
    DATA_NOT_FOUND("C404", "정보를 불러올 수 없습니다.", 404),
    METHOD_NOT_ALLOWED("C405", "지원하지 않는 요청 방식입니다.", 405),
    REGION_REQUIRED("U4001", "동네를 먼저 설정해 주세요.", 400),
    CATEGORY_NOT_FOUND("L4001", "카테고리를 찾을 수 없습니다.", 400),
    LISTING_FORBIDDEN("L4031", "본인 매물만 바꿀 수 있습니다.", 403),
    LISTING_NOT_FOUND("L4041", "매물을 찾을 수 없습니다.", 404),
    LISTING_NOT_ON_SALE("L4091", "판매 중인 매물만 바꿀 수 있습니다.", 409),
    UNKNOWN_ERROR("C500", "오류가 발생하였습니다.", 500);

    private final String code;
    private final String message;
    private final int httpStatus;

    ErrorCode(String code, String message, int httpStatus) {
        this.code = code;
        this.message = message;
        this.httpStatus = httpStatus;
    }
}