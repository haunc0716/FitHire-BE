package com.haunc0716.fithire.service;

import com.haunc0716.fithire.configuration.AuthProperties;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ForgotPasswordRateLimitService {

    private final AuthProperties authProperties;
    private final Map<String, EmailAttemptState> states = new ConcurrentHashMap<>();

    public boolean isAllowed(String normalizedEmail) {
        Instant now = Instant.now();
        EmailAttemptState state = states.computeIfAbsent(normalizedEmail, ignored -> new EmailAttemptState());

        boolean allowed;
        synchronized (state) {
            pruneAttempts(state, now);

            long cooldownSeconds = authProperties.getPasswordResetRequest().getCooldownSeconds();
            if (state.lastAttemptAt != null && state.lastAttemptAt.plusSeconds(cooldownSeconds).isAfter(now)) {
                allowed = false;
            } else {
                int maxRequestsPerWindow = authProperties.getPasswordResetRequest().getMaxRequestsPerWindow();
                if (state.attempts.size() >= maxRequestsPerWindow) {
                    allowed = false;
                } else {
                    state.attempts.addLast(now);
                    state.lastAttemptAt = now;
                    allowed = true;
                }
            }
        }

        cleanupIfStale(normalizedEmail, state, now);
        return allowed;
    }

    private void pruneAttempts(EmailAttemptState state, Instant now) {
        long windowMinutes = authProperties.getPasswordResetRequest().getRequestWindowMinutes();
        Instant threshold = now.minus(windowMinutes, ChronoUnit.MINUTES);
        while (!state.attempts.isEmpty() && state.attempts.peekFirst().isBefore(threshold)) {
            state.attempts.removeFirst();
        }
    }

    private void cleanupIfStale(String normalizedEmail, EmailAttemptState state, Instant now) {
        synchronized (state) {
            pruneAttempts(state, now);
            if (!state.attempts.isEmpty()) {
                return;
            }

            if (state.lastAttemptAt == null) {
                states.remove(normalizedEmail, state);
                return;
            }

            long cooldownSeconds = authProperties.getPasswordResetRequest().getCooldownSeconds();
            if (!state.lastAttemptAt.plusSeconds(cooldownSeconds).isAfter(now)) {
                states.remove(normalizedEmail, state);
            }
        }
    }

    private static final class EmailAttemptState {
        private final Deque<Instant> attempts = new ArrayDeque<>();
        private Instant lastAttemptAt;
    }
}
