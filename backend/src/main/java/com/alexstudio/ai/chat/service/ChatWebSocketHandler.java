package com.alexstudio.ai.chat.service;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import com.alexstudio.ai.chat.dto.ChatMessageDto;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;
import jakarta.annotation.PreDestroy;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;

@Component
public class ChatWebSocketHandler extends TextWebSocketHandler {
    private final Map<String, Client> clients = new ConcurrentHashMap<>();
    private final ThreadPoolExecutor outbound = new ThreadPoolExecutor(4, 8, 30, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(1_000));
    private final ObjectMapper json;
    private final JwtDecoder decoder;
    private final ChatService chat;

    public ChatWebSocketHandler(ObjectMapper json, JwtDecoder decoder, ChatService chat) {
        this.json = json;
        this.decoder = decoder;
        this.chat = chat;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        if (clients.size() >= 200) {
            session.close(CloseStatus.SERVICE_RESTARTED);
            return;
        }
        clients.put(session.getId(), new Client(new ConcurrentWebSocketSessionDecorator(session, 5_000, 65_536)));
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage text) throws Exception {
        Client client = clients.get(session.getId());
        if (client == null) {
            return;
        }
        try {
            JsonNode input = json.readTree(text.getPayload());
            String type = input.path("type").asText();
            if (client.userId == null) {
                if (!"AUTH".equals(type)) {
                    close(session);
                    return;
                }
                authenticate(client, input.path("token").asText(), session);
                return;
            }
            if ("PING".equals(type)) {
                send(client, Map.of("type", "PONG"));
            } else if ("SEND".equals(type)) {
                decoder.decode(client.token);
                client.lastValidated = Instant.now();
                UUID clientId = UUID.fromString(input.path("clientMessageId").asText());
                ChatService.SendResult result = chat.send(client.userId, clientId, input.path("content").asText(null));
                send(client, Map.of("type", "SENT", "message", result.message()));
                if (result.created()) {
                    broadcast(result.message(), client);
                }
            } else {
                sendError(client, "INVALID_MESSAGE", 0);
            }
        } catch (ChatLimitException exception) {
            sendError(client, exception.getCode(), exception.getRetryAfterSeconds());
        } catch (JwtException exception) {
            close(session);
        } catch (Exception exception) {
            sendError(client, "INVALID_MESSAGE", 0);
        }
    }

    private synchronized void authenticate(Client client, String token, WebSocketSession session) throws IOException {
        try {
            Long userId = Long.valueOf(decoder.decode(token).getSubject());
            long current = clients.values().stream().filter(item -> userId.equals(item.userId)).count();
            if (current >= 2) {
                sendError(client, "TOO_MANY_CONNECTIONS", 0);
                close(session);
                return;
            }
            client.token = token;
            client.userId = userId;
            client.lastValidated = Instant.now();
            send(client, Map.of("type", "AUTH_OK"));
        } catch (JwtException | NumberFormatException exception) {
            close(session);
        }
    }

    private void broadcast(ChatMessageDto message, Client sender) {
        for (Client client : clients.values()) {
            if (client != sender && client.userId != null) {
                try {
                    outbound.execute(() -> {
                        try {
                            send(client, Map.of("type", "MESSAGE", "message", message));
                        } catch (IOException exception) {
                            close(client.session);
                        }
                    });
                } catch (RejectedExecutionException exception) {
                    close(client.session);
                }
            }
        }
    }

    public void broadcast(ChatMessageDto message) {
        broadcast(message, null);
    }

    @PreDestroy
    public void stopOutbound() {
        outbound.shutdownNow();
    }

    private void sendError(Client client, String code, long retryAfterSeconds) throws IOException {
        send(client, Map.of("type", "ERROR", "code", code, "retryAfterSeconds", retryAfterSeconds));
    }

    private void send(Client client, Object payload) throws IOException {
        client.session.sendMessage(new TextMessage(json.writeValueAsString(payload)));
    }

    private void close(WebSocketSession session) {
        clients.remove(session.getId());
        try {
            session.close();
        } catch (IOException ignored) {
            // A disconnected client has no cleanup work beyond removing its session.
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        clients.remove(session.getId());
    }

    @Scheduled(fixedDelay = 5_000)
    public void closeInvalidSessions() {
        Instant now = Instant.now();
        for (Client client : clients.values()) {
            if (client.userId == null) {
                if (Duration.between(client.connectedAt, now).toSeconds() >= 5) {
                    close(client.session);
                }
            } else if (Duration.between(client.lastValidated, now).toSeconds() >= 60) {
                try {
                    decoder.decode(client.token);
                    client.lastValidated = now;
                } catch (JwtException exception) {
                    close(client.session);
                }
            }
        }
    }

    private static class Client {
        private final WebSocketSession session;
        private final Instant connectedAt = Instant.now();
        private volatile Instant lastValidated;
        private volatile Long userId;
        private volatile String token;

        private Client(WebSocketSession session) {
            this.session = session;
        }
    }
}
