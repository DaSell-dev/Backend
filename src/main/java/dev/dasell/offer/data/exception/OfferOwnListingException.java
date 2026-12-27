package dev.dasell.offer.data.exception;

import dev.dasell.common.response.ErrorCode;
import dev.dasell.common.response.GlobalException;

public class OfferOwnListingException extends GlobalException {
    public OfferOwnListingException() {
        super(ErrorCode.OFFER_OWN_LISTING);
    }
}
