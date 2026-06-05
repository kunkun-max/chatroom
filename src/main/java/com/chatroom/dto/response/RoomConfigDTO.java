package com.chatroom.dto.response;

import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
public class RoomConfigDTO {
    private String roomId;
    private Integer roomMode;
    private String themeColor;
    private Integer bgType;
    private String bgUrl;
    private List<String> tags;
    private Map<String, Object> modeConfig;
}
