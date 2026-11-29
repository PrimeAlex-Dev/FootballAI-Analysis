package com.alexstudio.ai.chat.service;

public class ChatLimitException extends RuntimeException {
    private final String code;
    private final long retryAfterSeconds;

    public ChatLimitException(String code, long retryAfterSeconds) {
        super(code);
        this.code = code;
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public String getCode() {
        return code;
    }

    public long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
