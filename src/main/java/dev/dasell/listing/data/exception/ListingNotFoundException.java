package dev.dasell.listing.data.exception;

import dev.dasell.common.response.ErrorCode;
import dev.dasell.common.response.GlobalException;

public class ListingNotFoundException extends GlobalException {
    public ListingNotFoundException() {
        super(ErrorCode.LISTING_NOT_FOUND);
    }
}
