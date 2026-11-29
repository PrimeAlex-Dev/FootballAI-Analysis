package com.alexstudio.ai.chat.dto;

import java.time.Instant;
import java.util.UUID;
import com.alexstudio.ai.user.entity.UserRole;

public record ChatMessageDto(Long id, Long userId, String username, UserRole role, UUID clientMessageId, String content,
        Instant createdAt) {
}
