package com.example.webApplication.Service;

import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.webApplication.Repository.OtpRepo;
import com.example.webApplication.Repository.RefreshTokenRepo;

/**
 * Periodically purges expired OTP codes and refresh tokens (FR-6.1).
 */
@Service
public class CleanupJobService {
    private static final Logger log = LoggerFactory.getLogger(CleanupJobService.class);

    private final OtpRepo otpRepo;
    private final RefreshTokenRepo refreshTokenRepo;

    public CleanupJobService(OtpRepo otpRepo, RefreshTokenRepo refreshTokenRepo) {
        this.otpRepo = otpRepo;
        this.refreshTokenRepo = refreshTokenRepo;
    }

    @Scheduled(cron = "${app.cleanup.cron:0 0 3 * * *}", zone = "UTC")
    @Transactional
    public void purgeExpiredTokens() {
        Instant now = Instant.now();
        int deletedOtps = otpRepo.deleteByExpiresAtBefore(now);
        int deletedRefreshTokens = refreshTokenRepo.deleteByExpiresAtBefore(now);
        log.info("Scheduled cleanup completed at {}: removed {} expired OTP codes and {} expired refresh tokens",
            now, deletedOtps, deletedRefreshTokens);
    }
}
