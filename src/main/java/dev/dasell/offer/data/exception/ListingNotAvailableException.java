package dev.dasell.offer.data.exception;

import dev.dasell.common.response.ErrorCode;
import dev.dasell.common.response.GlobalException;

public class ListingNotAvailableException extends GlobalException {
    public ListingNotAvailableException() {
        super(ErrorCode.LISTING_NOT_AVAILABLE);
    }
}
