package dev.dasell.offer.data.exception;

import dev.dasell.common.response.ErrorCode;
import dev.dasell.common.response.GlobalException;

public class TradeDateInvalidException extends GlobalException {
    public TradeDateInvalidException() {
        super(ErrorCode.TRADE_DATE_INVALID);
    }
}
