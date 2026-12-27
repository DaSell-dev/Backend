package dev.dasell.offer.data.exception;

import dev.dasell.common.response.ErrorCode;
import dev.dasell.common.response.GlobalException;

public class OfferSelfActionException extends GlobalException {
    public OfferSelfActionException() {
        super(ErrorCode.OFFER_SELF_ACTION);
    }
}
