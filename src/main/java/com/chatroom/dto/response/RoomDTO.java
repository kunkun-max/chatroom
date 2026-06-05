package com.chatroom.dto.response;

import lombok.Data;

import java.util.List;

@Data
public class RoomDTO {
    private String roomId;
    private String roomName;
    private String description;
    private Integer isPublic;
    private Long createTime;
    private String creatorId;
    private Integer userCount;

    private Integer roomMode;
    private String themeColor;
    private Integer bgType;
    private String bgUrl;
    private String coverUrl;
    private List<String> tags;
}
