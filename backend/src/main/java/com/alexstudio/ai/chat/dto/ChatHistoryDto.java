package com.alexstudio.ai.chat.dto;

import java.util.List;

public record ChatHistoryDto(List<ChatMessageDto> messages, boolean hasMore) {
}
