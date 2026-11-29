package com.alexstudio.ai.chat.repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import com.alexstudio.ai.chat.dto.ChatMessageDto;
import com.alexstudio.ai.user.entity.UserRole;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class ChatRepository {
    private static final String MESSAGE_SELECT = "SELECT m.id, m.user_id, u.username, u.role, m.client_message_id, "
            + "m.content, m.created_at FROM chat_messages m JOIN users u ON u.id = m.user_id ";
    private final JdbcTemplate jdbc;

    public ChatRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<ChatMessageDto> recent(Long beforeId, Instant cutoff, int limit) {
        String sql = MESSAGE_SELECT + "WHERE m.created_at > ? " + (beforeId == null ? "" : "AND m.id < ? ")
                + "ORDER BY m.id DESC LIMIT ?";
        Object[] arguments = beforeId == null
                ? new Object[]{Timestamp.from(cutoff), limit}
                : new Object[]{Timestamp.from(cutoff), beforeId, limit};
        return jdbc.query(sql, (result, row) -> map(result), arguments);
    }

    public ChatMessageDto findByClientId(Long userId, UUID clientId) {
        List<ChatMessageDto> found = jdbc.query(MESSAGE_SELECT + "WHERE m.user_id = ? AND m.client_message_id = ?",
                (result, row) -> map(result), userId, clientId);
        return found.isEmpty() ? null : found.getFirst();
    }

    public ChatMessageDto insert(Long userId, UUID clientId, String content, Instant now) {
        Long id = jdbc.queryForObject(
                "INSERT INTO chat_messages (user_id, client_message_id, content, created_at) "
                        + "VALUES (?, ?, ?, ?) RETURNING id",
                Long.class, userId, clientId, content, Timestamp.from(now));
        return jdbc.queryForObject(MESSAGE_SELECT + "WHERE m.id = ?", (result, row) -> map(result), id);
    }

    public void ensureRateRow(Long userId, Instant now) {
        jdbc.update("INSERT INTO chat_rate_limits (user_id, updated_at) VALUES (?, ?) "
                + "ON CONFLICT (user_id) DO NOTHING", userId, Timestamp.from(now));
    }

    public RateRow lockRateRow(Long userId) {
        return jdbc.queryForObject(
                "SELECT last_sent_at, hour_started_at, hour_count, day_started_at, day_count "
                        + "FROM chat_rate_limits WHERE user_id = ? FOR UPDATE",
                (result, row) -> new RateRow(instant(result.getTimestamp(1)), instant(result.getTimestamp(2)),
                        result.getInt(3), instant(result.getTimestamp(4)), result.getInt(5)),
                userId);
    }

    public void updateRate(Long userId, Instant now, Instant hourStart, int hourCount, Instant dayStart, int dayCount) {
        jdbc.update(
                "UPDATE chat_rate_limits SET last_sent_at = ?, hour_started_at = ?, hour_count = ?, "
                        + "day_started_at = ?, day_count = ?, updated_at = ? WHERE user_id = ?",
                Timestamp.from(now), Timestamp.from(hourStart), hourCount, Timestamp.from(dayStart), dayCount,
                Timestamp.from(now), userId);
    }

    public int deleteExpired(Instant cutoff, int limit) {
        return jdbc.update("DELETE FROM chat_messages WHERE id IN (SELECT id FROM chat_messages "
                + "WHERE created_at <= ? ORDER BY created_at, id LIMIT ?)", Timestamp.from(cutoff), limit);
    }

    private ChatMessageDto map(java.sql.ResultSet result) throws java.sql.SQLException {
        return new ChatMessageDto(result.getLong(1), result.getLong(2), result.getString(3),
                UserRole.valueOf(result.getString(4)), result.getObject(5, UUID.class), result.getString(6),
                result.getTimestamp(7).toInstant());
    }

    private Instant instant(Timestamp value) {
        return value == null ? null : value.toInstant();
    }

    public record RateRow(Instant lastSentAt, Instant hourStartedAt, int hourCount, Instant dayStartedAt,
            int dayCount) {
    }
}
