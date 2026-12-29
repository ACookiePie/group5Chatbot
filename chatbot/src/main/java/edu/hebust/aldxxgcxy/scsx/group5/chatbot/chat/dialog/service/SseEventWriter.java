package edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.dialog.service;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.JsonUtil;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** SSE 写入：单行 JSON data、15 秒注释保活、断连回调和幂等关闭。 */
@Slf4j
public class SseEventWriter implements ChatEventSink {

    private final SseEmitter emitter;
    private final AtomicBoolean closed = new AtomicBoolean(false);
    private final AtomicReference<Runnable> disconnectListener = new AtomicReference<>();
    private final ScheduledFuture<?> pingFuture;

    public SseEventWriter(SseEmitter emitter, ScheduledExecutorService scheduler) {
        this.emitter = emitter;
        this.pingFuture = scheduler.scheduleAtFixedRate(this::ping, 15, 15, TimeUnit.SECONDS);
    }

    @Override
    public synchronized void send(String event, Object data) {
        if (closed.get()) {
            return;
        }
        try {
            emitter.send(SseEmitter.event()
                    .name(event)
                    .data(JsonUtil.toJson(data), MediaType.TEXT_PLAIN));
        } catch (Exception e) {
            closeFromContainer();
        }
    }

    @Override
    public void complete() {
        if (closed.compareAndSet(false, true)) {
            cancelPing();
            try {
                emitter.complete();
            } catch (Exception e) {
                log.debug("sse complete failed: {}", e.getMessage());
            }
        }
    }

    /** 容器回调（客户端断开/超时/发送失败）时进入，触发对话取消与落库。 */
    public void closeFromContainer() {
        if (closed.compareAndSet(false, true)) {
            cancelPing();
            Runnable listener = disconnectListener.get();
            if (listener != null) {
                try {
                    listener.run();
                } catch (Exception e) {
                    log.warn("chat disconnect listener failed: {}", e.getMessage());
                }
            }
        }
    }

    private synchronized void ping() {
        if (closed.get()) {
            return;
        }
        try {
            emitter.send(SseEmitter.event().comment("ping"));
        } catch (Exception e) {
            closeFromContainer();
        }
    }

    private void cancelPing() {
        try {
            pingFuture.cancel(false);
        } catch (Exception ignored) {
            // ignore
        }
    }

    @Override
    public boolean isClosed() {
        return closed.get();
    }

    @Override
    public void setDisconnectListener(Runnable listener) {
        disconnectListener.set(listener);
        if (closed.get() && listener != null) {
            try {
                listener.run();
            } catch (Exception e) {
                log.warn("chat disconnect listener failed: {}", e.getMessage());
            }
        }
    }
}
