package com.chatroom.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class RoomCreateRequest {
    @NotBlank(message = "Room name cannot be blank")
    @Size(min = 2, max = 50, message = "Room name length must be between 2 and 50")
    private String roomName;

    private String description;

    private Integer isPublic = 1;

    private Integer roomMode = 1;

    private String themeColor = "#d85b6f";

    private Integer bgType = 0;

    private String bgUrl;

    private String coverUrl;

    private List<String> tags;

    private String joinPassword;
}
