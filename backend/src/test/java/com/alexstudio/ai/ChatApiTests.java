package com.alexstudio.ai;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import com.alexstudio.ai.chat.service.ChatLimitException;
import com.alexstudio.ai.chat.service.ChatService;
import com.alexstudio.ai.user.dto.UserDtos;
import com.alexstudio.ai.user.entity.UserRole;
import com.alexstudio.ai.user.repository.UserRepository;
import com.alexstudio.ai.user.service.UserService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, useMainMethod = SpringBootTest.UseMainMethod.ALWAYS)
@ActiveProfiles("test")
class ChatApiTests {
    @LocalServerPort
    private int port;
    @Autowired
    private ChatService chat;
    @Autowired
    private UserService userService;
    @Autowired
    private UserRepository users;
    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void historyRateLimitsAndExpiry() {
        UserDtos.UserResponse user = createUser();
        try {
            UUID clientId = UUID.randomUUID();
            var first = chat.send(user.id(), clientId, "  Chào mọi người  ");
            assertThat(first.created()).isTrue();
            assertThat(first.message().content()).isEqualTo("Chào mọi người");
            assertThat(first.message().role()).isEqualTo(UserRole.CUSTOMER);
            assertThat(chat.send(user.id(), clientId, "Chào mọi người").created()).isFalse();
            assertThatThrownBy(() -> chat.send(user.id(), UUID.randomUUID(), "Tin tiếp"))
                    .isInstanceOfSatisfying(ChatLimitException.class, error -> {
                        assertThat(error.getCode()).isEqualTo("TOO_FAST");
                        assertThat(error.getRetryAfterSeconds()).isPositive();
                    });
            assertThat(chat.history(null, 30).messages()).extracting("id").contains(first.message().id());
            assertThat(chat.history(first.message().id(), 30).messages()).extracting("id")
                    .doesNotContain(first.message().id());
            assertThatThrownBy(() -> chat.history(null, 51)).hasMessage("Invalid chat page");

            Instant now = Instant.now();
            jdbc.update(
                    "UPDATE chat_rate_limits SET last_sent_at = ?, hour_started_at = ?, hour_count = 30, "
                            + "day_started_at = ?, day_count = 30 WHERE user_id = ?",
                    Timestamp.from(now.minusSeconds(10)), Timestamp.from(now), Timestamp.from(now), user.id());
            assertThatThrownBy(() -> chat.send(user.id(), UUID.randomUUID(), "Tin giờ")).isInstanceOfSatisfying(
                    ChatLimitException.class, error -> assertThat(error.getCode()).isEqualTo("HOURLY_LIMIT"));
            jdbc.update("UPDATE chat_rate_limits SET hour_started_at = ?, day_count = 100 WHERE user_id = ?",
                    Timestamp.from(now.minus(Duration.ofHours(2))), user.id());
            assertThatThrownBy(() -> chat.send(user.id(), UUID.randomUUID(), "Tin ngày")).isInstanceOfSatisfying(
                    ChatLimitException.class, error -> assertThat(error.getCode()).isEqualTo("DAILY_LIMIT"));

            jdbc.update("UPDATE chat_messages SET created_at = ? WHERE id = ?",
                    Timestamp.from(now.minus(Duration.ofHours(25))), first.message().id());
            assertThat(chat.history(null, 30).messages()).extracting("id").doesNotContain(first.message().id());
            chat.deleteExpired();
            assertThat(jdbc.queryForObject("SELECT count(*) FROM chat_messages WHERE id = ?", Integer.class,
                    first.message().id())).isZero();
        } finally {
            users.deleteById(user.id());
        }
    }

    @Test
    void websocketAuthenticatesBroadcastsAndHistoryRequiresLogin() throws Exception {
        UserDtos.UserResponse sender = createUser();
        UserDtos.UserResponse receiver = createUser();
        try (HttpClient http = HttpClient.newHttpClient()) {
            assertThat(history(http, null).statusCode()).isEqualTo(401);
            String senderToken = login(http, sender.username());
            String receiverToken = login(http, receiver.username());
            Listener senderEvents = new Listener();
            Listener receiverEvents = new Listener();
            WebSocket senderSocket = http.newWebSocketBuilder()
                    .buildAsync(URI.create("ws://localhost:" + port + "/api/chat/ws"), senderEvents).join();
            WebSocket receiverSocket = http.newWebSocketBuilder()
                    .buildAsync(URI.create("ws://localhost:" + port + "/api/chat/ws"), receiverEvents).join();
            try {
                senderSocket.sendText("{\"type\":\"AUTH\",\"token\":\"" + senderToken + "\"}", true).join();
                receiverSocket.sendText("{\"type\":\"AUTH\",\"token\":\"" + receiverToken + "\"}", true).join();
                assertThat(senderEvents.next()).contains("AUTH_OK");
                assertThat(receiverEvents.next()).contains("AUTH_OK");
                String clientId = UUID.randomUUID().toString();
                String payload = "{\"type\":\"SEND\",\"clientMessageId\":\"" + clientId
                        + "\",\"content\":\"Xin chào\"}";
                senderSocket.sendText(payload, true).join();
                assertThat(senderEvents.next()).contains("SENT", "Xin chào");
                assertThat(receiverEvents.next()).contains("MESSAGE", "Xin chào");
                senderSocket.sendText(payload, true).join();
                assertThat(senderEvents.next()).contains("SENT");
                assertThat(history(http, senderToken).statusCode()).isEqualTo(200);
                assertThat(history(http, senderToken).body()).contains("Xin chào");
            } finally {
                senderSocket.sendClose(WebSocket.NORMAL_CLOSURE, "done").join();
                receiverSocket.sendClose(WebSocket.NORMAL_CLOSURE, "done").join();
            }
        } finally {
            users.deleteById(sender.id());
            users.deleteById(receiver.id());
        }
    }

    @Test
    void httpSendWorksWithoutSocketAndBroadcastsToConnectedClients() throws Exception {
        UserDtos.UserResponse sender = createUser(UserRole.EXPERT);
        UserDtos.UserResponse receiver = createUser();
        try (HttpClient http = HttpClient.newHttpClient()) {
            String senderToken = login(http, sender.username());
            String receiverToken = login(http, receiver.username());
            Listener receiverEvents = new Listener();
            WebSocket receiverSocket = http.newWebSocketBuilder()
                    .buildAsync(URI.create("ws://localhost:" + port + "/api/chat/ws"), receiverEvents).join();
            try {
                receiverSocket.sendText("{\"type\":\"AUTH\",\"token\":\"" + receiverToken + "\"}", true).join();
                assertThat(receiverEvents.next()).contains("AUTH_OK");
                String clientId = UUID.randomUUID().toString();
                String body = "{\"clientMessageId\":\"" + clientId + "\",\"content\":\"Tin HTTP\"}";
                HttpRequest request = HttpRequest
                        .newBuilder(URI.create("http://localhost:" + port + "/api/chat/messages"))
                        .header("Authorization", "Bearer " + senderToken).header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(body)).build();
                HttpResponse<String> sent = http.send(request, HttpResponse.BodyHandlers.ofString());
                assertThat(sent.statusCode()).isEqualTo(200);
                assertThat(sent.body()).contains("\"role\":\"EXPERT\"");
                assertThat(receiverEvents.next()).contains("MESSAGE", "Tin HTTP", "EXPERT");
                assertThat(http.send(request, HttpResponse.BodyHandlers.ofString()).statusCode()).isEqualTo(200);
                HttpRequest limited = HttpRequest
                        .newBuilder(URI.create("http://localhost:" + port + "/api/chat/messages"))
                        .header("Authorization", "Bearer " + senderToken).header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(
                                "{\"clientMessageId\":\"" + UUID.randomUUID() + "\",\"content\":\"Tin tiếp\"}"))
                        .build();
                HttpResponse<String> response = http.send(limited, HttpResponse.BodyHandlers.ofString());
                assertThat(response.statusCode()).isEqualTo(429);
                assertThat(response.body()).contains("TOO_FAST", "retryAfterSeconds");
            } finally {
                receiverSocket.sendClose(WebSocket.NORMAL_CLOSURE, "done").join();
            }
        } finally {
            users.deleteById(sender.id());
            users.deleteById(receiver.id());
        }
    }

    private UserDtos.UserResponse createUser() {
        return createUser(UserRole.CUSTOMER);
    }

    private UserDtos.UserResponse createUser(UserRole role) {
        return userService.create("chat" + UUID.randomUUID().toString().replace("-", ""), "Pass123", role);
    }

    private String login(HttpClient http, String username) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/auth/login"))
                .timeout(Duration.ofSeconds(10)).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers
                        .ofString("{\"username\":\"" + username + "\",\"password\":\"Pass123\"}"))
                .build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).isEqualTo(200);
        return JsonPath.read(response.body(), "$.accessToken");
    }

    private HttpResponse<String> history(HttpClient http, String token) throws Exception {
        HttpRequest.Builder request = HttpRequest
                .newBuilder(URI.create("http://localhost:" + port + "/api/chat/messages"))
                .timeout(Duration.ofSeconds(10));
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return http.send(request.GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    private static class Listener implements WebSocket.Listener {
        private final LinkedBlockingQueue<String> events = new LinkedBlockingQueue<>();
        private final StringBuilder buffer = new StringBuilder();

        @Override
        public java.util.concurrent.CompletionStage<?> onText(WebSocket socket, CharSequence data, boolean last) {
            buffer.append(data);
            if (last) {
                events.add(buffer.toString());
                buffer.setLength(0);
            }
            socket.request(1);
            return CompletableFuture.completedFuture(null);
        }

        String next() throws InterruptedException {
            return events.poll(10, TimeUnit.SECONDS);
        }
    }
}
