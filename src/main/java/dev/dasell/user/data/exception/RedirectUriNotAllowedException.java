package dev.dasell.user.data.exception;

import dev.dasell.common.response.ErrorCode;
import dev.dasell.common.response.GlobalException;

public class RedirectUriNotAllowedException extends GlobalException {
    public RedirectUriNotAllowedException() {
        super(ErrorCode.REDIRECT_URI_NOT_ALLOWED);
    }
}
