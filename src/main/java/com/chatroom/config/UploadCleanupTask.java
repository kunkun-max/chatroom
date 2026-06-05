package com.chatroom.config;

import com.chatroom.util.FileStorageUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class UploadCleanupTask {
    private static final Logger log = LoggerFactory.getLogger(UploadCleanupTask.class);

    private final FileStorageUtil fileStorageUtil;

    @Value("${file.retention-days:90}")
    private int retentionDays;

    public UploadCleanupTask(FileStorageUtil fileStorageUtil) {
        this.fileStorageUtil = fileStorageUtil;
    }

    @Scheduled(cron = "${file.cleanup-cron:0 15 4 * * *}")
    public void cleanupExpiredUploads() {
        if (retentionDays <= 0) {
            return;
        }
        try {
            int removed = fileStorageUtil.cleanupOldFiles(retentionDays);
            if (removed > 0) {
                log.info("Upload cleanup finished, removed {} expired files (retentionDays={})", removed, retentionDays);
            }
        } catch (Exception e) {
            log.warn("Upload cleanup failed: {}", e.getMessage());
        }
    }
}

