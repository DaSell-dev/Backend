package dev.dasell.user.data.exception;

import dev.dasell.common.response.ErrorCode;
import dev.dasell.common.response.GlobalException;

public class KakaoAuthFailedException extends GlobalException {
    public KakaoAuthFailedException() {
        super(ErrorCode.KAKAO_AUTH_FAILED);
    }
}
