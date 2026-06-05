package com.chatroom.controller;

import com.chatroom.dto.response.CommonResponse;
import com.chatroom.entity.User;
import com.chatroom.service.UserService;
import com.chatroom.util.FileStorageUtil;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@RestController
@RequestMapping("/api/files")
public class FileController {
    private final FileStorageUtil fileStorageUtil;
    private final UserService userService;

    public FileController(FileStorageUtil fileStorageUtil, UserService userService) {
        this.fileStorageUtil = fileStorageUtil;
        this.userService = userService;
    }

    @PostMapping("/upload-image")
    public CommonResponse<String> uploadImage(@RequestParam("file") MultipartFile file) throws IOException {
        // Ensure requester is a valid user (auth enforced by security filter).
        UserDetails userDetails = (UserDetails) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        User user = userService.findByUsername(userDetails.getUsername());
        if (user == null) {
            throw new RuntimeException("User not found");
        }

        String imageUrl = fileStorageUtil.storeImage(file);
        String baseUrl = ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString();
        String fullImageUrl = imageUrl.startsWith("http") ? imageUrl : baseUrl + imageUrl;
        return CommonResponse.success(fullImageUrl);
    }
}
