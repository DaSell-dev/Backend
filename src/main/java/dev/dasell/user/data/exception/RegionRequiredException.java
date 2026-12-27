package dev.dasell.user.data.exception;

import dev.dasell.common.response.ErrorCode;
import dev.dasell.common.response.GlobalException;

public class RegionRequiredException extends GlobalException {
    public RegionRequiredException() {
        super(ErrorCode.REGION_REQUIRED);
    }
}
