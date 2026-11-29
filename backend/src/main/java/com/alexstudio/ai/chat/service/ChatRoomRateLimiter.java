package com.alexstudio.ai.chat.service;

import org.springframework.stereotype.Component;

@Component
public class ChatRoomRateLimiter {
    private static final double MAX_TOKENS = 10;
    private double tokens = MAX_TOKENS;
    private long lastRefill = System.nanoTime();

    public synchronized void claim() {
        long now = System.nanoTime();
        tokens = Math.min(MAX_TOKENS, tokens + (now - lastRefill) / 1_000_000_000.0 * MAX_TOKENS);
        lastRefill = now;
        if (tokens < 1) {
            throw new ChatLimitException("ROOM_BUSY", 1);
        }
        tokens -= 1;
    }
}
