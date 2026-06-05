package com.chatroom.controller;

import com.chatroom.dto.request.DmConversationCreateRequest;
import com.chatroom.dto.request.DmConversationPinRequest;
import com.chatroom.dto.response.CommonResponse;
import com.chatroom.dto.response.DmConversationDTO;
import com.chatroom.entity.User;
import com.chatroom.service.DmService;
import com.chatroom.service.UserService;
import jakarta.validation.Valid;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/dm")
public class DmController {

    private final DmService dmService;
    private final UserService userService;

    public DmController(DmService dmService, UserService userService) {
        this.dmService = dmService;
        this.userService = userService;
    }

    @GetMapping("/conversations")
    public CommonResponse<List<DmConversationDTO>> listConversations() {
        return CommonResponse.success(dmService.listConversations(getCurrentUserId()));
    }

    @PostMapping("/conversations")
    public CommonResponse<DmConversationDTO> getOrCreateConversation(@Valid @RequestBody DmConversationCreateRequest request) {
        return CommonResponse.success(dmService.getOrCreateConversation(getCurrentUserId(), request.getPeerUserId()));
    }

    @PutMapping("/conversations/{roomId}/pin")
    public CommonResponse<Void> pinConversation(
            @PathVariable String roomId,
            @Valid @RequestBody DmConversationPinRequest request
    ) {
        dmService.pinConversation(getCurrentUserId(), roomId, request.getPinned());
        return CommonResponse.success();
    }

    @PostMapping("/conversations/{roomId}/read")
    public CommonResponse<Void> markConversationRead(@PathVariable String roomId) {
        dmService.markConversationRead(getCurrentUserId(), roomId);
        return CommonResponse.success();
    }

    private String getCurrentUserId() {
        UserDetails userDetails = (UserDetails) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        User user = userService.findByUsername(userDetails.getUsername());
        return user.getUserId();
    }
}
