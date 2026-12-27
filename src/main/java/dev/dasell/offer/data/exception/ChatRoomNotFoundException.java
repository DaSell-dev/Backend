package dev.dasell.offer.data.exception;

import dev.dasell.common.response.ErrorCode;
import dev.dasell.common.response.GlobalException;

public class ChatRoomNotFoundException extends GlobalException {
    public ChatRoomNotFoundException() {
        super(ErrorCode.CHAT_ROOM_NOT_FOUND);
    }
}
