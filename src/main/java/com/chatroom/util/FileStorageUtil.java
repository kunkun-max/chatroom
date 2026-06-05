package com.chatroom.util;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.UUID;

@Component
public class FileStorageUtil {

    @Value("${file.upload-path}")
    private String uploadPath;

    @Value("${file.access-url}")
    private String accessUrl;

    @Value("${file.max-image-size-bytes:5242880}")
    private long maxImageSizeBytes;

    @Value("${file.min-free-space-bytes:8589934592}")
    private long minFreeSpaceBytes;

    public String storeImage(MultipartFile file) throws IOException {
        validateImageFile(file);

        Path uploadDir = Paths.get(uploadPath).toAbsolutePath().normalize();
        Files.createDirectories(uploadDir);
        ensureDiskHasSafeSpace(uploadDir, file.getSize());

        String extension = resolveExtension(file);
        String fileName = UUID.randomUUID() + extension;
        Path target = uploadDir.resolve(fileName).normalize();

        try (InputStream in = file.getInputStream()) {
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        }

        return normalizeAccessUrl(accessUrl) + fileName;
    }

    public int cleanupOldFiles(int retentionDays) throws IOException {
        if (retentionDays <= 0) {
            return 0;
        }
        Path uploadDir = Paths.get(uploadPath).toAbsolutePath().normalize();
        if (!Files.exists(uploadDir)) {
            return 0;
        }
        Instant cutoff = Instant.now().minus(retentionDays, ChronoUnit.DAYS);
        int removed = 0;
        try (var paths = Files.list(uploadDir)) {
            for (Path file : (Iterable<Path>) paths::iterator) {
                if (!Files.isRegularFile(file)) {
                    continue;
                }
                FileTime modified = Files.getLastModifiedTime(file);
                if (modified.toInstant().isBefore(cutoff)) {
                    Files.deleteIfExists(file);
                    removed++;
                }
            }
        }
        return removed;
    }

    private void validateImageFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new RuntimeException("File cannot be empty");
        }
        String contentType = String.valueOf(file.getContentType());
        if (!contentType.toLowerCase(Locale.ROOT).startsWith("image/")) {
            throw new RuntimeException("Only image files are supported");
        }
        long size = Math.max(0L, file.getSize());
        if (size > maxImageSizeBytes) {
            throw new RuntimeException("Image size cannot exceed " + (maxImageSizeBytes / 1024 / 1024) + "MB");
        }
    }

    private void ensureDiskHasSafeSpace(Path uploadDir, long incomingSize) {
        long usable = uploadDir.toFile().getUsableSpace();
        long remaining = usable - Math.max(0L, incomingSize);
        if (remaining < minFreeSpaceBytes) {
            throw new RuntimeException("Server disk space is too low; image upload is temporarily disabled");
        }
    }

    private String resolveExtension(MultipartFile file) {
        String contentType = String.valueOf(file.getContentType()).toLowerCase(Locale.ROOT);
        if ("image/webp".equals(contentType)) {
            return ".webp";
        }
        if ("image/jpeg".equals(contentType) || "image/jpg".equals(contentType)) {
            return ".jpg";
        }
        if ("image/png".equals(contentType)) {
            return ".png";
        }
        if ("image/gif".equals(contentType)) {
            return ".gif";
        }

        String originalName = file.getOriginalFilename();
        if (originalName != null) {
            int idx = originalName.lastIndexOf('.');
            if (idx > -1 && idx < originalName.length() - 1) {
                String ext = originalName.substring(idx).toLowerCase(Locale.ROOT);
                if (ext.equals(".webp") || ext.equals(".jpg") || ext.equals(".jpeg") || ext.equals(".png") || ext.equals(".gif")) {
                    return ext.equals(".jpeg") ? ".jpg" : ext;
                }
            }
        }
        return ".png";
    }

    private String normalizeAccessUrl(String rawAccessUrl) {
        if (rawAccessUrl == null || rawAccessUrl.isBlank()) {
            return "/uploads/";
        }
        return rawAccessUrl.endsWith("/") ? rawAccessUrl : rawAccessUrl + "/";
    }
}
