package dev.dasell.offer.data.exception;

import dev.dasell.common.response.ErrorCode;
import dev.dasell.common.response.GlobalException;

public class OfferNotFoundException extends GlobalException {
    public OfferNotFoundException() {
        super(ErrorCode.OFFER_NOT_FOUND);
    }
}
