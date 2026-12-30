package edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * 启动时回收异常退出遗留的 streaming 助手消息，避免空消息永久残留。
 */
@Slf4j
@Component
@Profile("!test")
@RequiredArgsConstructor
public class ChatStreamingMessageRecovery implements ApplicationRunner {

    private final ChatMessageService messageService;

    @Override
    public void run(ApplicationArguments args) {
        try {
            int recovered = messageService.recoverStuckStreamingMessages();
            if (recovered > 0) {
                log.warn("recovered {} stuck streaming chat messages", recovered);
            }
        } catch (Exception e) {
            log.warn("recover stuck streaming chat messages failed: {}", e.getMessage());
        }
    }
}
