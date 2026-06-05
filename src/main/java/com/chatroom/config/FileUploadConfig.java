package com.chatroom.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.net.URI;
import java.nio.file.Paths;

@Configuration
public class FileUploadConfig implements WebMvcConfigurer {

    @Value("${file.upload-path}")
    private String uploadPath;

    @Value("${file.access-url}")
    private String accessUrl;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String resourcePattern = resolveResourcePattern(accessUrl);
        String location = Paths.get(uploadPath).toAbsolutePath().normalize().toUri().toString();

        registry.addResourceHandler(resourcePattern)
                .addResourceLocations(location);
    }

    private String resolveResourcePattern(String rawAccessUrl) {
        String pathPart = rawAccessUrl;
        if (rawAccessUrl.startsWith("http://") || rawAccessUrl.startsWith("https://")) {
            pathPart = URI.create(rawAccessUrl).getPath();
        }

        if (pathPart == null || pathPart.isBlank()) {
            pathPart = "/uploads/";
        }

        if (!pathPart.startsWith("/")) {
            pathPart = "/" + pathPart;
        }

        if (!pathPart.endsWith("/")) {
            pathPart = pathPart + "/";
        }

        return pathPart + "**";
    }
}
