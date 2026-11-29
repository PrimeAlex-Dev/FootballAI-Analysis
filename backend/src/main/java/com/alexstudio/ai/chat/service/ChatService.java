package com.alexstudio.ai.chat.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import com.alexstudio.ai.chat.dto.ChatHistoryDto;
import com.alexstudio.ai.chat.dto.ChatMessageDto;
import com.alexstudio.ai.chat.repository.ChatRepository;
import com.alexstudio.ai.chat.repository.ChatRepository.RateRow;
import com.alexstudio.ai.common.exception.BusinessException;
import com.alexstudio.ai.user.entity.UserStatus;
import com.alexstudio.ai.user.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ChatService {
    private static final Duration RETENTION = Duration.ofHours(24);
    private final ChatRepository messages;
    private final UserRepository users;
    private final ChatRoomRateLimiter roomLimit;
    private final Clock clock;

    public ChatService(ChatRepository messages, UserRepository users, ChatRoomRateLimiter roomLimit, Clock clock) {
        this.messages = messages;
        this.users = users;
        this.roomLimit = roomLimit;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public ChatHistoryDto history(Long beforeId, int size) {
        if (size < 1 || size > 50 || beforeId != null && beforeId < 1) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Invalid chat page");
        }
        List<ChatMessageDto> newestFirst = messages.recent(beforeId, clock.instant().minus(RETENTION), size + 1);
        boolean hasMore = newestFirst.size() > size;
        List<ChatMessageDto> page = new ArrayList<>(newestFirst.subList(0, Math.min(size, newestFirst.size())));
        Collections.reverse(page);
        return new ChatHistoryDto(page, hasMore);
    }

    @Transactional
    public SendResult send(Long userId, UUID clientMessageId, String rawContent) {
        if (clientMessageId == null || rawContent == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Invalid chat message");
        }
        String content = rawContent.trim();
        if (content.isEmpty() || content.codePointCount(0, content.length()) > 500) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Invalid chat message");
        }
        if (users.findById(userId).filter(user -> user.getStatus() == UserStatus.ACTIVE).isEmpty()) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "Chat account unavailable");
        }
        Instant now = clock.instant();
        messages.ensureRateRow(userId, now);
        RateRow rate = messages.lockRateRow(userId);
        ChatMessageDto existing = messages.findByClientId(userId, clientMessageId);
        if (existing != null) {
            return new SendResult(existing, false);
        }
        checkWait(rate.lastSentAt(), Duration.ofSeconds(5), now, "TOO_FAST");
        Instant hourStart = activeStart(rate.hourStartedAt(), Duration.ofHours(1), now);
        if (rate.hourCount() >= 30 && hourStart.equals(rate.hourStartedAt())) {
            throw limited("HOURLY_LIMIT", rate.hourStartedAt().plus(Duration.ofHours(1)), now);
        }
        Instant dayStart = activeStart(rate.dayStartedAt(), RETENTION, now);
        if (rate.dayCount() >= 100 && dayStart.equals(rate.dayStartedAt())) {
            throw limited("DAILY_LIMIT", rate.dayStartedAt().plus(RETENTION), now);
        }
        roomLimit.claim();
        ChatMessageDto saved = messages.insert(userId, clientMessageId, content, now);
        messages.updateRate(userId, now, hourStart, hourStart.equals(rate.hourStartedAt()) ? rate.hourCount() + 1 : 1,
                dayStart, dayStart.equals(rate.dayStartedAt()) ? rate.dayCount() + 1 : 1);
        return new SendResult(saved, true);
    }

    @Scheduled(fixedDelay = 600_000, initialDelay = 600_000)
    public void deleteExpired() {
        Instant cutoff = clock.instant().minus(RETENTION);
        for (int batch = 0; batch < 10; batch++) {
            if (messages.deleteExpired(cutoff, 1_000) < 1_000) {
                break;
            }
        }
    }

    private Instant activeStart(Instant startedAt, Duration duration, Instant now) {
        return startedAt == null || !now.isBefore(startedAt.plus(duration)) ? now : startedAt;
    }

    private void checkWait(Instant startedAt, Duration duration, Instant now, String code) {
        if (startedAt != null && now.isBefore(startedAt.plus(duration))) {
            throw limited(code, startedAt.plus(duration), now);
        }
    }

    private ChatLimitException limited(String code, Instant end, Instant now) {
        return new ChatLimitException(code, Math.max(1, Duration.between(now, end).toSeconds() + 1));
    }

    public record SendResult(ChatMessageDto message, boolean created) {
    }
}
