package dev.dasell.user.data.exception;

import dev.dasell.common.response.ErrorCode;
import dev.dasell.common.response.GlobalException;

public class KakaoUnavailableException extends GlobalException {
    public KakaoUnavailableException() {
        super(ErrorCode.KAKAO_UNAVAILABLE);
    }
}
