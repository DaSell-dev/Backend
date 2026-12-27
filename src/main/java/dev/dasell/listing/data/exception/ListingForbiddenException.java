package dev.dasell.listing.data.exception;

import dev.dasell.common.response.ErrorCode;
import dev.dasell.common.response.GlobalException;

public class ListingForbiddenException extends GlobalException {
    public ListingForbiddenException() {
        super(ErrorCode.LISTING_FORBIDDEN);
    }
}
