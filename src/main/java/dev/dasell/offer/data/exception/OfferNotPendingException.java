package dev.dasell.offer.data.exception;

import dev.dasell.common.response.ErrorCode;
import dev.dasell.common.response.GlobalException;

public class OfferNotPendingException extends GlobalException {
    public OfferNotPendingException() {
        super(ErrorCode.OFFER_NOT_PENDING);
    }
}
