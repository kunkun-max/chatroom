package com.chatroom.controller;

import com.chatroom.dto.response.CommonResponse;
import com.chatroom.entity.User;
import com.chatroom.presence.PresenceTracker;
import com.chatroom.service.UserService;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/presence")
public class PresenceController {

    private final PresenceTracker presenceTracker;
    private final UserService userService;

    public PresenceController(PresenceTracker presenceTracker, UserService userService) {
        this.presenceTracker = presenceTracker;
        this.userService = userService;
    }

    @PostMapping("/heartbeat")
    public CommonResponse<Map<String, Object>> heartbeat() {
        User user = getCurrentUser();
        String displayName = (user.getNickname() != null && !user.getNickname().trim().isEmpty())
                ? user.getNickname().trim()
                : user.getUsername();
        presenceTracker.heartbeat(user.getUserId(), displayName, user.getAvatar());

        Map<String, Object> payload = new HashMap<>();
        payload.put("userId", user.getUserId());
        payload.put("online", presenceTracker.isUserOnline(user.getUserId()));
        payload.put("ts", System.currentTimeMillis());
        return CommonResponse.success(payload);
    }

    private User getCurrentUser() {
        UserDetails userDetails = (UserDetails) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        return userService.findByUsername(userDetails.getUsername());
    }
}

