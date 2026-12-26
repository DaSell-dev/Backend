package dev.dasell.user.data.exception;

import dev.dasell.common.response.ErrorCode;
import dev.dasell.common.response.GlobalException;

public class UserNotFoundException extends GlobalException {
    public UserNotFoundException() {
        super(ErrorCode.USER_DATA_NOT_FOUND);
    }
}