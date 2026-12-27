package dev.dasell.listing.data.exception;

import dev.dasell.common.response.ErrorCode;
import dev.dasell.common.response.GlobalException;

public class ListingNotOnSaleException extends GlobalException {
    public ListingNotOnSaleException() {
        super(ErrorCode.LISTING_NOT_ON_SALE);
    }
}
