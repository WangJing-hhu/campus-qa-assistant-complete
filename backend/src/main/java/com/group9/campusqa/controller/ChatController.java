package com.group9.campusqa.controller;

import com.group9.campusqa.common.Result;
import com.group9.campusqa.common.ResultCode;
import com.group9.campusqa.context.UserContext;
import com.group9.campusqa.dto.chat.ChatRequest;
import com.group9.campusqa.exception.BizException;
import com.group9.campusqa.service.RagService;
import com.group9.campusqa.vo.chat.ChatResponse;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 校园问答同步与 SSE 流式接口。 */
@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private static final Logger log = LoggerFactory.getLogger(ChatController.class);

    private final RagService ragService;
    private final Executor chatExecutor;
    private final long streamTimeoutMs;

    public ChatController(
            RagService ragService,
            @Qualifier("chatExecutor") Executor chatExecutor,
            @Value("${campus-qa.rag.stream-timeout-ms:120000}") long streamTimeoutMs) {
        this.ragService = ragService;
        this.chatExecutor = chatExecutor;
        this.streamTimeoutMs = Math.max(30_000L, streamTimeoutMs);
    }

    @PostMapping
    public Result<ChatResponse> chat(@Valid @RequestBody ChatRequest request) {
        return Result.success(ragService.ask(currentUserId(), request));
    }

    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@Valid @RequestBody ChatRequest request) {
        Long userId = currentUserId();
        SseEmitter emitter = new SseEmitter(streamTimeoutMs);
        AtomicBoolean disconnected = new AtomicBoolean(false);
        AtomicBoolean serverCompleted = new AtomicBoolean(false);

        emitter.onCompletion(() -> {
            if (!serverCompleted.get()) disconnected.set(true);
        });
        emitter.onTimeout(() -> disconnected.set(true));
        emitter.onError(error -> disconnected.set(true));

        chatExecutor.execute(() -> runStream(userId, request, emitter, disconnected, serverCompleted));
        return emitter;
    }

    private void runStream(Long userId, ChatRequest request, SseEmitter emitter,
                           AtomicBoolean disconnected, AtomicBoolean serverCompleted) {
        RagService.PreparedChat prepared = null;
        StringBuilder partialAnswer = new StringBuilder();
        long startedAt = System.currentTimeMillis();
        try {
            prepared = ragService.prepare(userId, request);
            send(emitter, "meta", Map.of(
                    "conversationId", prepared.getConversationId(),
                    "recordId", prepared.getRecordId(),
                    "model", prepared.getModel(),
                    "sources", prepared.getSources()));
            send(emitter, "sources", Map.of("sources", prepared.getSources()));

            RagService.PreparedChat finalPrepared = prepared;
            var result = ragService.stream(
                    finalPrepared,
                    token -> {
                        if (disconnected.get()) return;
                        partialAnswer.append(token);
                        try {
                            send(emitter, "token", Map.of("text", token));
                        } catch (RuntimeException e) {
                            disconnected.set(true);
                            throw e;
                        }
                    },
                    disconnected::get);

            if (result.isInterrupted() || disconnected.get()) {
                ragService.markInterrupted(prepared, partialAnswer.toString(), startedAt);
                return;
            }

            send(emitter, "done", Map.of("recordId", prepared.getRecordId()));
            serverCompleted.set(true);
            emitter.complete();
        } catch (Exception e) {
            log.error("流式问答失败: userId={}, conversationId={}", userId,
                    prepared == null ? null : prepared.getConversationId(), e);
            if (prepared != null && disconnected.get()) {
                ragService.markInterrupted(prepared, partialAnswer.toString(), startedAt);
                return;
            }
            if (prepared != null) {
                ragService.markFailed(prepared, partialAnswer.toString(), e, startedAt);
            }
            if (!disconnected.get()) {
                try {
                    send(emitter, "error", Map.of("message", safeMessage(e)));
                } catch (RuntimeException ignored) {
                    // 客户端已经断开，无需再次发送。
                }
                serverCompleted.set(true);
                emitter.complete();
            }
        }
    }

    private void send(SseEmitter emitter, String event, Object data) {
        try {
            emitter.send(SseEmitter.event().name(event).data(data));
        } catch (IOException | IllegalStateException e) {
            throw new ClientDisconnectedException(e);
        }
    }

    private Long currentUserId() {
        UserContext.CurrentUser current = UserContext.get();
        if (current == null) {
            throw new BizException(ResultCode.UNAUTHORIZED, "请先登录");
        }
        return current.id();
    }

    private String safeMessage(Throwable error) {
        String message = error.getMessage();
        if (message == null || message.isBlank()) return "问答服务暂时不可用，请稍后重试";
        return message.substring(0, Math.min(message.length(), 200));
    }

    private static class ClientDisconnectedException extends RuntimeException {
        ClientDisconnectedException(Throwable cause) { super("客户端已断开", cause); }
    }
}
