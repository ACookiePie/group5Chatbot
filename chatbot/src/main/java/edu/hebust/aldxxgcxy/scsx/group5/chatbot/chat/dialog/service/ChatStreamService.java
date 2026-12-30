package edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.dialog.service;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.dialog.dto.ChatRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.dialog.dto.EditRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.dialog.dto.RegenerateRequest;
import jakarta.annotation.PreDestroy;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** SSE 生命周期：同步预校验（失败走统一 JSON）-> 线程池执行流水线 -> 300s 超时/断开取消。 */
@Slf4j
@Service
public class ChatStreamService {

    private static final long SSE_TIMEOUT_MILLIS = 300_000L;
    private final ChatRunService runService;
    private final ExecutorService executor;
    private final ScheduledExecutorService pingScheduler;

    public ChatStreamService(ChatRunService runService) {
        this.runService = runService;
        this.executor = Executors.newFixedThreadPool(8, daemonFactory("chat-stream-"));
        this.pingScheduler = Executors.newSingleThreadScheduledExecutor(daemonFactory("chat-ping-"));
    }

    public SseEmitter startChat(Long userId, Long sessionId, ChatRequest request) {
        ChatStartPlan plan = runService.prepareChat(userId, sessionId, request);
        return start(plan);
    }

    public SseEmitter startRegenerate(Long userId, Long sessionId, RegenerateRequest request) {
        ChatStartPlan plan = runService.prepareRegenerate(userId, sessionId, request);
        return start(plan);
    }

    public SseEmitter startEdit(Long userId, Long sessionId, EditRequest request) {
        ChatStartPlan plan = runService.prepareEdit(userId, sessionId, request);
        return start(plan);
    }

    private SseEmitter start(ChatStartPlan plan) {
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MILLIS);
        SseEventWriter writer = new SseEventWriter(emitter, pingScheduler);
        emitter.onCompletion(writer::closeFromContainer);
        emitter.onError(error -> writer.closeFromContainer());
        emitter.onTimeout(() -> {
            writer.closeFromContainer();
            try {
                emitter.complete();
            } catch (Exception ignored) {
                // ignore
            }
        });
        try {
            executor.execute(() -> {
                try {
                    runService.start(plan, writer);
                } catch (Throwable error) {
                    log.error("chat stream task failed unexpectedly", error);
                    writer.send("error", Map.of("code", 50000, "message", "对话处理失败，请稍后重试"));
                    writer.complete();
                }
            });
        } catch (RuntimeException error) {
            log.warn("chat executor rejected task: {}", error.getMessage());
            writer.send("error", Map.of("code", 50000, "message", "服务繁忙，请稍后重试"));
            writer.complete();
        }
        return emitter;
    }

    private static ThreadFactory daemonFactory(String prefix) {
        AtomicInteger sequence = new AtomicInteger();
        return runnable -> {
            Thread thread = new Thread(runnable, prefix + sequence.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        };
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdownNow();
        pingScheduler.shutdownNow();
    }
}
