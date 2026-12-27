package dev.dasell.offer.data.exception;

import dev.dasell.common.response.ErrorCode;
import dev.dasell.common.response.GlobalException;

public class DealNotFoundException extends GlobalException {
    public DealNotFoundException() {
        super(ErrorCode.DEAL_NOT_FOUND);
    }
}
