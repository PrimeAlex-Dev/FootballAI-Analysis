package com.alexstudio.ai.user.service;

import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.SecretKey;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import com.alexstudio.ai.common.exception.BusinessException;

@Service
public class RegistrationRateLimitService {
    private static final Duration WINDOW = Duration.ofHours(24);
    private final JdbcTemplate jdbc;
    private final SecretKey secret;

    public RegistrationRateLimitService(JdbcTemplate jdbc, SecretKey secret) {
        this.jdbc = jdbc;
        this.secret = secret;
    }

    public String keyFor(String ip) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(secret);
            return HexFormat.of().formatHex(mac.doFinal(("registration-ip:" + ip).getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException | InvalidKeyException exception) {
            throw new IllegalStateException("Cannot hash registration IP", exception);
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public long recordAttempt(String key) {
        Instant now = Instant.now();
        ensureRow(key, now);
        Window row = lock(key);
        if (!now.isBefore(row.startedAt().plus(WINDOW))) {
            jdbc.update(
                    "UPDATE registration_rate_limits SET window_started_at = ?, attempt_count = 1, "
                            + "success_count = 0, updated_at = ? WHERE ip_key = ?",
                    Timestamp.from(now), Timestamp.from(now), key);
            return 0;
        }
        if (row.attempts() >= 40 || row.successes() >= 5) {
            return Math.max(1, Duration.between(now, row.startedAt().plus(WINDOW)).toSeconds());
        }
        jdbc.update("UPDATE registration_rate_limits SET attempt_count = attempt_count + 1, updated_at = ? "
                + "WHERE ip_key = ?", Timestamp.from(now), key);
        return 0;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void claimSuccess(String key) {
        Instant now = Instant.now();
        Window row = lock(key);
        if (row.successes() >= 5) {
            throw new BusinessException(HttpStatus.TOO_MANY_REQUESTS, "Registration limit exceeded");
        }
        jdbc.update("UPDATE registration_rate_limits SET success_count = success_count + 1, updated_at = ? "
                + "WHERE ip_key = ?", Timestamp.from(now), key);
    }

    @Scheduled(cron = "0 0 3 * * *")
    public void removeExpiredRows() {
        jdbc.update("DELETE FROM registration_rate_limits WHERE updated_at < ?",
                Timestamp.from(Instant.now().minus(Duration.ofDays(2))));
    }

    private void ensureRow(String key, Instant now) {
        jdbc.update(
                "INSERT INTO registration_rate_limits "
                        + "(ip_key, window_started_at, attempt_count, success_count, updated_at) "
                        + "VALUES (?, ?, 0, 0, ?) ON CONFLICT (ip_key) DO NOTHING",
                key, Timestamp.from(now), Timestamp.from(now));
    }

    private Window lock(String key) {
        return jdbc.queryForObject(
                "SELECT window_started_at, attempt_count, success_count "
                        + "FROM registration_rate_limits WHERE ip_key = ? FOR UPDATE",
                (result, row) -> new Window(result.getTimestamp(1).toInstant(), result.getInt(2), result.getInt(3)),
                key);
    }

    private record Window(Instant startedAt, int attempts, int successes) {
    }
}
