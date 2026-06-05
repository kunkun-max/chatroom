package com.chatroom.service;

import com.chatroom.dto.request.LoginRequest;
import com.chatroom.dto.request.RegisterRequest;
import com.chatroom.dto.response.JwtAuthResponse;
import com.chatroom.dto.request.UserProfileUpdateRequest;
import com.chatroom.dto.response.UserSearchDTO;
import com.chatroom.entity.User;

import java.util.List;

public interface UserService {
    void register(RegisterRequest request);

    JwtAuthResponse login(LoginRequest request);

    User findByUsername(String username);

    List<UserSearchDTO> searchUsers(String keyword, String currentUserId, int size);

    User updateProfile(String username, UserProfileUpdateRequest request);
}
