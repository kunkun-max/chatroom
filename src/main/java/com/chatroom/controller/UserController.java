package com.chatroom.controller;

import com.chatroom.dto.response.CommonResponse;
import com.chatroom.dto.request.UserProfileUpdateRequest;
import com.chatroom.dto.response.UserProfileDTO;
import com.chatroom.dto.response.UserSearchDTO;
import com.chatroom.entity.User;
import com.chatroom.service.UserService;
import jakarta.validation.Valid;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/users")
public class UserController {
    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/me")
    public CommonResponse<UserProfileDTO> getMe() {
        UserDetails userDetails = (UserDetails) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        User user = userService.findByUsername(userDetails.getUsername());
        UserProfileDTO dto = new UserProfileDTO();
        dto.setUserId(user.getUserId());
        dto.setUsername(user.getUsername());
        dto.setNickname(user.getNickname());
        dto.setAvatar(user.getAvatar());
        return CommonResponse.success(dto);
    }

    @PutMapping("/me")
    public CommonResponse<UserProfileDTO> updateMe(@Valid @RequestBody UserProfileUpdateRequest request) {
        UserDetails userDetails = (UserDetails) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        User updated = userService.updateProfile(userDetails.getUsername(), request);

        UserProfileDTO dto = new UserProfileDTO();
        dto.setUserId(updated.getUserId());
        dto.setUsername(updated.getUsername());
        dto.setNickname(updated.getNickname());
        dto.setAvatar(updated.getAvatar());
        return CommonResponse.success(dto);
    }

    @GetMapping("/search")
    public CommonResponse<List<UserSearchDTO>> searchUsers(
            @RequestParam String keyword,
            @RequestParam(defaultValue = "10") int size
    ) {
        UserDetails userDetails = (UserDetails) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        User user = userService.findByUsername(userDetails.getUsername());
        return CommonResponse.success(userService.searchUsers(keyword, user.getUserId(), size));
    }
}
