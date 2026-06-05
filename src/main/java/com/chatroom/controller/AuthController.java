package com.chatroom.controller;

import com.chatroom.dto.request.LoginRequest;
import com.chatroom.dto.request.RegisterRequest;
import com.chatroom.dto.response.CommonResponse;
import com.chatroom.dto.response.JwtAuthResponse;
import com.chatroom.service.UserService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final UserService userService;

    public AuthController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/register")
    public CommonResponse<Void> register(@Valid @RequestBody RegisterRequest request) {
        userService.register(request);
        return CommonResponse.success();
    }

    @PostMapping("/login")
    public CommonResponse<JwtAuthResponse> login(@Valid @RequestBody LoginRequest request) {
        JwtAuthResponse response = userService.login(request);
        return CommonResponse.success(response);
    }
}