package dev.dasell.offer.data.exception;

import dev.dasell.common.response.ErrorCode;
import dev.dasell.common.response.GlobalException;

public class ChatRoomForbiddenException extends GlobalException {
    public ChatRoomForbiddenException() {
        super(ErrorCode.CHAT_ROOM_FORBIDDEN);
    }
}
