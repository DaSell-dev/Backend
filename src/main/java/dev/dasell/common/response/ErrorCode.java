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
    REDIRECT_URI_NOT_ALLOWED("U4002", "허용되지 않은 리다이렉트 URI입니다.", 400),
    KAKAO_AUTH_FAILED("U4011", "카카오 인증에 실패했습니다. 다시 로그인해 주세요.", 401),
    CATEGORY_NOT_FOUND("L4001", "카테고리를 찾을 수 없습니다.", 400),
    LISTING_FORBIDDEN("L4031", "본인 매물만 바꿀 수 있습니다.", 403),
    LISTING_NOT_FOUND("L4041", "매물을 찾을 수 없습니다.", 404),
    LISTING_NOT_ON_SALE("L4091", "판매 중인 매물만 바꿀 수 있습니다.", 409),
    TRADE_DATE_INVALID("O4001", "거래일은 오늘부터 14일 안이어야 합니다.", 400),
    OFFER_SELF_ACTION("O4031", "본인이 보낸 제안은 수락하거나 거절할 수 없습니다.", 403),
    CHAT_ROOM_FORBIDDEN("O4032", "채팅방 참여자만 할 수 있습니다.", 403),
    OFFER_OWN_LISTING("O4033", "본인 매물에는 제안할 수 없습니다.", 403),
    CHAT_ROOM_NOT_FOUND("O4041", "채팅방을 찾을 수 없습니다.", 404),
    OFFER_NOT_FOUND("O4042", "거래 제안을 찾을 수 없습니다.", 404),
    DEAL_NOT_FOUND("O4043", "진행 중인 거래가 없습니다.", 404),
    OFFER_NOT_PENDING("O4091", "답을 기다리는 제안이 아니거나 그 사이 바뀌었습니다.", 409),
    LISTING_NOT_AVAILABLE("O4092", "이미 예약됐거나 판매 중이 아닌 매물입니다.", 409),
    UNKNOWN_ERROR("C500", "오류가 발생하였습니다.", 500),
    KAKAO_UNAVAILABLE("C502", "카카오 로그인 서버에 연결할 수 없습니다. 잠시 후 다시 시도해 주세요.", 502);

    private final String code;
    private final String message;
    private final int httpStatus;

    ErrorCode(String code, String message, int httpStatus) {
        this.code = code;
        this.message = message;
        this.httpStatus = httpStatus;
    }
}