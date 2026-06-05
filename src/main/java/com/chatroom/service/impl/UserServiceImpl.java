package com.chatroom.service.impl;

import com.chatroom.dto.request.LoginRequest;
import com.chatroom.dto.request.RegisterRequest;
import com.chatroom.dto.request.UserProfileUpdateRequest;
import com.chatroom.dto.response.JwtAuthResponse;
import com.chatroom.dto.response.UserSearchDTO;
import com.chatroom.entity.User;
import com.chatroom.repository.UserRepository;
import com.chatroom.service.UserService;
import com.chatroom.util.JwtUtil;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class UserServiceImpl implements UserService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtUtil jwtUtil;

    public UserServiceImpl(UserRepository userRepository, PasswordEncoder passwordEncoder,
                           AuthenticationManager authenticationManager, JwtUtil jwtUtil) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtUtil = jwtUtil;
    }

    @Override
    @Transactional
    public void register(RegisterRequest request) {
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new RuntimeException("Username already exists");
        }

        User user = new User();
        user.setUserId(UUID.randomUUID().toString());
        user.setUsername(request.getUsername());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setAvatar(request.getAvatar());
        user.setCreateTime(Instant.now().toEpochMilli());

        userRepository.save(user);
    }

    @Override
    public JwtAuthResponse login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        request.getUsername(),
                        request.getPassword()
                )
        );

        SecurityContextHolder.getContext().setAuthentication(authentication);
        String jwt = jwtUtil.generateToken(authentication);

        User user = userRepository.findByUsername(request.getUsername())
                .orElseThrow(() -> new RuntimeException("User not found"));

        user.setLastLoginTime(Instant.now().toEpochMilli());
        userRepository.save(user);

        return JwtAuthResponse.builder()
                .token(jwt)
                .tokenType("Bearer")
                .userId(user.getUserId())
                .username(user.getUsername())
                .nickname(user.getNickname())
                .avatar(user.getAvatar())
                .build();
    }

    @Override
    public User findByUsername(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("User not found"));
    }

    @Override
    public List<UserSearchDTO> searchUsers(String keyword, String currentUserId, int size) {
        String normalized = keyword == null ? "" : keyword.trim();
        if (normalized.isEmpty()) {
            return List.of();
        }

        int pageSize = Math.max(1, Math.min(size, 20));
        return userRepository
                .findByUsernameContainingIgnoreCaseAndUserIdNotOrderByUsernameAsc(
                        normalized,
                        currentUserId,
                        PageRequest.of(0, pageSize)
                )
                .stream()
                .map(user -> {
                    UserSearchDTO dto = new UserSearchDTO();
                    dto.setUserId(user.getUserId());
                    dto.setUsername(user.getUsername());
                    dto.setAvatar(user.getAvatar());
                    return dto;
                })
                .toList();
    }

    @Override
    @Transactional
    public User updateProfile(String username, UserProfileUpdateRequest request) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("User not found"));

        if (request.getNickname() != null) {
            String nickname = request.getNickname().trim();
            user.setNickname(nickname.isEmpty() ? null : nickname);
        }
        if (request.getAvatar() != null) {
            String avatar = request.getAvatar().trim();
            user.setAvatar(avatar.isEmpty() ? null : avatar);
        }

        return userRepository.save(user);
    }
}
