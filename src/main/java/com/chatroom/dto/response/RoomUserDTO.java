package com.chatroom.dto.response;

import lombok.Data;

@Data
public class RoomUserDTO {
    private String userId;
    private String username;
    private String avatar;
    private Long joinTime;
}
