package com.projects.chatapp.scheduler;

import com.projects.chatapp.repository.PasswordResetTokenRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
@Slf4j
@RequiredArgsConstructor
public class TokenCleanupScheduler {

    private final PasswordResetTokenRepository tokenRepository;

    // Run every hour (3600000 milliseconds)
    @Scheduled(fixedRate = 3600000)
    public void cleanExpiredOrUsedTokens(){
        try {
            long deletedCount = tokenRepository.deleteByExpiryDateBeforeOrUsedIsTrue(LocalDateTime.now());
            log.info("🧹 Cleaned up {} expired/used password reset tokens at {}", deletedCount, LocalDateTime.now());
        } catch (Exception e) {
            log.error("Error cleaning the tokens from the database", e);
        }
    }
}
