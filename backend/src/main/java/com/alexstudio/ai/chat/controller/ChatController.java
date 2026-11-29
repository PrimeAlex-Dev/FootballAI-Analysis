package com.alexstudio.ai.chat.controller;

import com.alexstudio.ai.chat.dto.ChatHistoryDto;
import com.alexstudio.ai.chat.dto.ChatMessageDto;
import com.alexstudio.ai.chat.service.ChatLimitException;
import com.alexstudio.ai.chat.service.ChatService;
import com.alexstudio.ai.chat.service.ChatWebSocketHandler;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/chat")
public class ChatController {
    private final ChatService chat;
    private final ChatWebSocketHandler socket;

    public ChatController(ChatService chat, ChatWebSocketHandler socket) {
        this.chat = chat;
        this.socket = socket;
    }

    @GetMapping("/messages")
    public ChatHistoryDto messages(Authentication authentication, @RequestParam(required = false) Long beforeId,
            @RequestParam(defaultValue = "30") int size) {
        return chat.history(beforeId, size);
    }

    @PostMapping("/messages")
    public ChatMessageDto send(Authentication authentication, @RequestBody SendRequest request) {
        ChatService.SendResult result = chat.send(Long.valueOf(authentication.getName()), request.clientMessageId(),
                request.content());
        if (result.created()) {
            socket.broadcast(result.message());
        }
        return result.message();
    }

    @ExceptionHandler(ChatLimitException.class)
    public ProblemDetail handleLimit(ChatLimitException exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, exception.getCode());
        problem.setProperty("code", exception.getCode());
        problem.setProperty("retryAfterSeconds", exception.getRetryAfterSeconds());
        return problem;
    }

    public record SendRequest(UUID clientMessageId, String content) {
    }
}
