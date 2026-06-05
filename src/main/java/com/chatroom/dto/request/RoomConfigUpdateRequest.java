package com.chatroom.dto.request;

import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
public class RoomConfigUpdateRequest {
    private Integer roomMode;
    private String themeColor;
    private Integer bgType;
    private String bgUrl;
    private List<String> tags;
    private Map<String, Object> modeConfig;
}
