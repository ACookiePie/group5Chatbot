package edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.dialog.service;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.PendingActionService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.ToolRegistry;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.dialog.dto.ChatRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.dialog.dto.EditRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.dialog.dto.RegenerateRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.entity.ChatMessage;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.entity.ChatSession;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.mapper.ChatMessageMapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.service.ChatMessageService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.service.ChatSessionService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.knowledge.search.KnowledgeHit;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.knowledge.search.KnowledgeSearchService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm.ModelConfig;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm.ModelConfigService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm.ModelInfo;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm.PromptConstants;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.entity.UserEntity;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.mapper.UserMapper;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Service;
import reactor.core.Disposable;

/**
 * 2 号对话流水线：校验后落用户消息 -> 输入合规 -> 历史裁剪 -> 知识注入 -> 模型流式 -> 输出合规 -> 总结落库/usage/SSE。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChatRunService {

    private static final double MIN_KNOWLEDGE_SCORE = 0.15;
    private static final int MAX_CONTENT_LENGTH = 8000;
    private static final int MAX_REFERENCE_SUMMARY = 80;
    private static final String INTERNAL_CHAT_ERROR = "对话处理失败，请稍后重试";
    /** 这些工具只应对管理员开放；工具自身仍会再做权限校验。 */
    private static final Set<String> ADMIN_ONLY_TOOLS = Set.of("queryMembers", "proposeCreateMember",
            "proposeUpdateMemberRemark");

    private final ChatSessionService sessionService;
    private final ChatMessageService messageService;
    private final ChatMessageMapper chatMessageMapper;
    private final ModelConfigService modelConfigService;
    private final ChatModelGateway modelGateway;
    private final ChatContextBuilder contextBuilder;
    private final KnowledgeSearchService knowledgeSearchService;
    private final ToolRegistry toolRegistry;
    private final PendingActionService pendingActionService;
    private final ChatUsageLogger usageLogger;
    private final ChatImageService imageService;
    private final UserMapper userMapper;

    public ChatStartPlan prepareChat(Long userId, Long sessionId, ChatRequest request) {
        ChatSession session = sessionService.requireActiveOwned(sessionId, userId);
        if (request == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请求体不能为空");
        }
        String content = request.getContent() == null ? "" : request.getContent();
        List<String> imageUrls = imageService.normalizeUrls(request.getImageUrls());
        if (content.isBlank() && imageUrls.isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "消息内容和图片不能同时为空");
        }
        if (content.length() > MAX_CONTENT_LENGTH) {
            throw new BizException(ErrorCode.BAD_REQUEST, "消息内容不能超过 " + MAX_CONTENT_LENGTH + " 字");
        }
        ModelConfig config = modelConfigService.resolve(userId,
                effectiveRequestedModel(request.getModel(), session.getModel()));
        requireVision(config.model(), imageUrls);
        imageService.validate(userId, imageUrls, true);
        return new ChatStartPlan(userId, sessionId, config.model(), config, content, imageUrls,
                ChatStartPlan.Mode.CHAT, null);
    }

    public ChatStartPlan prepareRegenerate(Long userId, Long sessionId, RegenerateRequest request) {
        ChatSession session = sessionService.requireActiveOwned(sessionId, userId);
        List<ChatMessage> recent = messageService.listRecent(sessionId, 100);
        ChatMessage lastUser = null;
        for (int i = recent.size() - 1; i >= 0; i--) {
            if ("user".equals(recent.get(i).getRole())) {
                lastUser = recent.get(i);
                break;
            }
        }
        if (lastUser == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "没有可重新生成的对话");
        }
        String content = lastUser.getContent() == null ? "" : lastUser.getContent();
        List<String> imageUrls = imageService.normalizeUrls(
                imageService.parseStoredUrls(lastUser.getImageUrls()));
        String requestedModel = request == null ? null : request.getModel();
        ModelConfig config = modelConfigService.resolve(userId,
                effectiveRequestedModel(requestedModel, session.getModel()));
        requireVision(config.model(), imageUrls);
        imageService.validate(userId, imageUrls, true);
        return new ChatStartPlan(userId, sessionId, config.model(), config, content, imageUrls,
                ChatStartPlan.Mode.REGENERATE, lastUser.getId());
    }

    public ChatStartPlan prepareEdit(Long userId, Long sessionId, EditRequest request) {
        ChatSession session = sessionService.requireActiveOwned(sessionId, userId);
        if (request == null || request.getMessageId() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "messageId 不能为空");
        }
        ChatMessage target = chatMessageMapper.selectById(request.getMessageId());
        if (target == null || !sessionId.equals(target.getSessionId()) || !userId.equals(target.getUserId())) {
            throw new BizException(ErrorCode.NOT_FOUND, "消息不存在");
        }
        if (!"user".equals(target.getRole())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "只能编辑用户消息");
        }
        if ("superseded".equals(target.getStatus())) {
            throw new BizException(ErrorCode.STATE_ERROR, "消息已被替换，不能编辑");
        }
        String content = request.getContent() == null ? "" : request.getContent();
        List<String> imageUrls = request.getImageUrls() == null
                ? imageService.normalizeUrls(imageService.parseStoredUrls(target.getImageUrls()))
                : imageService.normalizeUrls(request.getImageUrls());
        if (content.isBlank() && imageUrls.isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "消息内容和图片不能同时为空");
        }
        if (content.length() > MAX_CONTENT_LENGTH) {
            throw new BizException(ErrorCode.BAD_REQUEST, "消息内容不能超过 " + MAX_CONTENT_LENGTH + " 字");
        }
        ModelConfig config = modelConfigService.resolve(userId,
                effectiveRequestedModel(request.getModel(), session.getModel()));
        requireVision(config.model(), imageUrls);
        imageService.validate(userId, imageUrls, true);
        return new ChatStartPlan(userId, sessionId, config.model(), config, content, imageUrls,
                ChatStartPlan.Mode.EDIT, target.getId());
    }

    /** 由 SSE 服务在线程池线程调用；方法内部订阅模型流并立即返回。 */
    public void start(ChatStartPlan plan, ChatEventSink sink) {
        Run run = new Run(plan, sink);
        sink.setDisconnectListener(run::abort);
        run.start();
    }

    private String effectiveRequestedModel(String requested, String sessionModel) {
        String model = requested == null ? "" : requested.trim();
        if (model.isEmpty()) {
            model = sessionModel == null ? "" : sessionModel.trim();
        }
        if (model.length() > 100) {
            throw new BizException(ErrorCode.BAD_REQUEST, "模型名不能超过 100 字");
        }
        return model.isEmpty() ? null : model;
    }

    private void requireVision(String model, List<String> imageUrls) {
        if (imageUrls == null || imageUrls.isEmpty()) {
            return;
        }
        boolean vision = modelConfigService.listModels().stream()
                .filter(Objects::nonNull)
                .anyMatch(info -> model.equals(info.name()) && Boolean.TRUE.equals(info.vision()));
        if (!vision) {
            throw new BizException(ErrorCode.BAD_REQUEST, "当前模型不支持图片识别，请切换支持视觉的模型");
        }
    }

    private List<KnowledgeHit> searchKnowledge(String query) {
        if (query == null || query.isBlank()) {
            return List.of();
        }
        List<KnowledgeHit> hits = knowledgeSearchService.search(query, 5);
        if (hits == null) {
            return List.of();
        }
        return hits.stream()
                .filter(Objects::nonNull)
                .filter(hit -> hit.getScore() == null || hit.getScore() >= MIN_KNOWLEDGE_SCORE)
                .limit(5)
                .toList();
    }

    private String buildSystemPrompt(List<KnowledgeHit> hits) {
        StringBuilder sb = new StringBuilder(PromptConstants.SYSTEM_PROMPT);
        if (hits.isEmpty()) {
            return sb.toString();
        }
        sb.append("\n\n【参考资料】\n");
        int index = 1;
        for (KnowledgeHit hit : hits) {
            sb.append(index++).append(". 名称：").append(nullToEmpty(hit.getName())).append('\n');
            appendLine(sb, "别名", hit.getAlias());
            appendLine(sb, "分类", hit.getCategory());
            appendLine(sb, "功效", hit.getEffects());
            appendLine(sb, "注意事项", hit.getNotes());
            appendLine(sb, "禁忌", hit.getContraindication());
            appendLine(sb, "出处", hit.getSource());
        }
        sb.append("仅依据以上参考资料回答中药科普，资料未覆盖的内容直接说知识库暂未收录。不要编造资料中没有的信息。");
        return sb.toString();
    }

    private static void appendLine(StringBuilder sb, String label, String value) {
        if (value != null && !value.isBlank()) {
            sb.append("   ").append(label).append('：').append(value).append('\n');
        }
    }

    private List<Map<String, Object>> buildReferences(List<KnowledgeHit> hits, String answer) {
        List<Map<String, Object>> refs = new ArrayList<>();
        if (hits.isEmpty() || answer == null || answer.isBlank()) {
            return refs;
        }
        String lower = answer.toLowerCase(Locale.ROOT);
        for (KnowledgeHit hit : hits) {
            if (!mentioned(hit, lower)) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("knowledgeId", hit.getKnowledgeId());
            item.put("name", hit.getName());
            String summary = hit.getEffects() != null && !hit.getEffects().isBlank()
                    ? hit.getEffects() : hit.getNotes();
            item.put("summary", truncate(summary == null ? "" : summary, MAX_REFERENCE_SUMMARY));
            item.put("source", hit.getSource() == null ? "" : hit.getSource());
            refs.add(item);
        }
        return refs;
    }

    private boolean mentioned(KnowledgeHit hit, String lowerAnswer) {
        String name = hit.getName() == null ? "" : hit.getName().trim();
        if (name.length() >= 2 && lowerAnswer.contains(name.toLowerCase(Locale.ROOT))) {
            return true;
        }
        String alias = hit.getAlias();
        if (alias == null || alias.isBlank()) {
            return false;
        }
        for (String part : alias.split("[\\s,，、/;；]+")) {
            String token = part.trim();
            if (token.length() >= 2 && lowerAnswer.contains(token.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return "";
        }
        return value.length() > max ? value.substring(0, max) : value;
    }

    private record PartialOutput(String content, boolean blocked) {
    }

    /** 模型列表中的 tools 标记决定是否传入工具；未收录的模型按不支持工具处理，避免供应商报错。 */
    private boolean supportsTools(String modelName) {
        List<ModelInfo> models = modelConfigService.listModels();
        if (models == null) {
            return false;
        }
        return models.stream()
                .filter(Objects::nonNull)
                .filter(info -> modelName.equals(info.name()))
                .findFirst()
                .map(info -> Boolean.TRUE.equals(info.tools()))
                .orElse(false);
    }

    private boolean isAdmin(Long userId) {
        UserEntity user = userId == null ? null : userMapper.selectById(userId);
        return user != null && "admin".equalsIgnoreCase(user.getRole())
                && user.getStatus() != null && user.getStatus() == 1;
    }

    private List<ToolCallback> wrapTools(ChatEventSink sink) {
        List<ToolCallback> wrapped = new ArrayList<>();
        ToolCallback[] callbacks = toolRegistry.getToolCallbacks();
        if (callbacks != null) {
            for (ToolCallback callback : callbacks) {
                if (callback != null) {
                    wrapped.add(new EmittingToolCallback(callback, sink, pendingActionService));
                }
            }
        }
        return wrapped;
    }

    private static boolean isTimeout(Throwable throwable) {
        Throwable current = throwable;
        int depth = 0;
        while (current != null && depth++ < 8) {
            if (current instanceof TimeoutException || current instanceof SocketTimeoutException
                    || current.getClass().getSimpleName().toLowerCase(Locale.ROOT).contains("timeout")) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    /** 一次对话运行的状态与收尾；abort 与 finish 均由 finished 保证只执行一次。 */
    private final class Run {

        private final ChatStartPlan plan;
        private final ChatEventSink sink;
        private final AtomicBoolean finished = new AtomicBoolean(false);
        private final AtomicBoolean modelInvoked = new AtomicBoolean(false);
        private final AtomicInteger promptTokens = new AtomicInteger(0);
        private final AtomicInteger completionTokens = new AtomicInteger(0);
        private final AtomicReference<Disposable> subscription = new AtomicReference<>();
        private final StringBuffer buffer = new StringBuffer();
        private volatile ChatMessage assistant;
        private volatile Long userMessageId;
        private volatile List<KnowledgeHit> hits = List.of();
        private volatile long startNanos = System.nanoTime();

        private Run(ChatStartPlan plan, ChatEventSink sink) {
            this.plan = plan;
            this.sink = sink;
        }

        void start() {
            if (finished.get()) {
                return;
            }
            startNanos = System.nanoTime();
            try {
                sessionService.requireActiveOwned(plan.sessionId(), plan.userId());
                String effectiveContent = plan.content() == null ? "" : plan.content();
                if (plan.mode() == ChatStartPlan.Mode.CHAT) {
                    ChatMessage userMessage = messageService.appendUserMessage(plan.sessionId(), plan.userId(),
                            plan.content(), plan.model(), plan.imageUrls());
                    this.userMessageId = userMessage.getId();
                } else if (plan.mode() == ChatStartPlan.Mode.REGENERATE) {
                    ChatMessageService.RegenerateStart started = messageService.startRegenerate(
                            plan.sessionId(), plan.userId(), plan.anchorMessageId(), plan.model());
                    this.userMessageId = started.userMessage().getId();
                    this.assistant = started.assistantMessage();
                    effectiveContent = started.userMessage().getContent() == null
                            ? "" : started.userMessage().getContent();
                    if (finished.get()) {
                        markAbortedMessage(started.assistantMessage(), "用户中止生成");
                        return;
                    }
                } else if (plan.mode() == ChatStartPlan.Mode.EDIT) {
                    if (plan.anchorMessageId() == null) {
                        throw new BizException(ErrorCode.BAD_REQUEST, "缺少要编辑的用户消息");
                    }
                    ChatMessage created = messageService.editAndAppendAssistant(plan.sessionId(), plan.userId(),
                            plan.anchorMessageId(), plan.content(), plan.model(), plan.imageUrls());
                    this.userMessageId = plan.anchorMessageId();
                    this.assistant = created;
                    if (finished.get()) {
                        markAbortedMessage(created, "用户中止生成");
                        return;
                    }
                } else {
                    throw new BizException(ErrorCode.BAD_REQUEST, "不支持的对话模式");
                }
                if (finished.get()) {
                    return;
                }

                boolean inputBlocked = ChatCompliance.isInputBlocked(effectiveContent);
                List<Message> history = List.of();
                String systemPrompt = "";
                List<ToolCallback> tools = List.of();
                if (!inputBlocked) {
                    hits = searchKnowledge(effectiveContent);
                    systemPrompt = buildSystemPrompt(hits);
                    if (supportsTools(plan.model())) {
                        tools = wrapTools(sink);
                        if (!isAdmin(plan.userId())) {
                            tools = tools.stream()
                                    .filter(tool -> !ADMIN_ONLY_TOOLS.contains(tool.getToolDefinition().name()))
                                    .toList();
                        }
                    }
                    if (finished.get()) {
                        return;
                    }
                    history = contextBuilder.build(plan.sessionId(), plan.userId(), plan.config(),
                            systemPrompt, tools);
                    if (finished.get()) {
                        return;
                    }
                }

                ChatMessage created = this.assistant;
                if (created == null) {
                    created = messageService.appendAssistantMessage(
                            plan.sessionId(), plan.userId(), plan.model());
                    this.assistant = created;
                    if (finished.get()) {
                        markAbortedMessage(created, "用户中止生成");
                        return;
                    }
                }
                Map<String, Object> startEvent = new LinkedHashMap<>();
                startEvent.put("messageId", created.getId());
                startEvent.put("userMessageId", userMessageId);
                startEvent.put("sessionId", plan.sessionId());
                startEvent.put("model", plan.model());
                sink.send("start", startEvent);
                if (finished.get()) {
                    return;
                }

                if (inputBlocked) {
                    String refusal = ChatCompliance.refusal(ChatCompliance.isEmergency(effectiveContent));
                    buffer.append(refusal);
                    sink.send("delta", Map.of("content", refusal));
                    finishSuccess(refusal, true, List.of(), 0, 0, false);
                    return;
                }

                Map<String, Object> toolContext = new HashMap<>();
                toolContext.put(ToolRegistry.CTX_USER_ID, plan.userId());
                toolContext.put(ToolRegistry.CTX_SESSION_ID, plan.sessionId());
                toolContext.put(ToolRegistry.CTX_MESSAGE_ID, created.getId());
                ChatGatewayRequest request = new ChatGatewayRequest(plan.config(),
                        systemPrompt, history, tools, toolContext);
                modelInvoked.set(true);
                Disposable disposable = modelGateway.stream(request).subscribe(this::onNext, this::onError, this::onComplete);
                subscription.set(disposable);
                if (finished.get()) {
                    disposable.dispose();
                }
            } catch (BizException e) {
                log.warn("chat run rejected after SSE connected, sessionId={}, mode={}, code={}, message={}",
                        plan.sessionId(), plan.mode(), e.getErrorCode().getCode(), e.getMessage());
                finishError(ErrorCode.INTERNAL_ERROR.getCode(), INTERNAL_CHAT_ERROR, modelInvoked.get());
            } catch (Exception e) {
                log.warn("chat run failed, sessionId={}, error={}", plan.sessionId(), e.getMessage(), e);
                finishError(ErrorCode.INTERNAL_ERROR.getCode(), INTERNAL_CHAT_ERROR, modelInvoked.get());
            }
        }

        private void onNext(ChatGatewayChunk chunk) {
            if (chunk == null || finished.get()) {
                return;
            }
            if (chunk.promptTokens() != null) {
                promptTokens.accumulateAndGet(Math.max(0, chunk.promptTokens()), Math::max);
            }
            if (chunk.completionTokens() != null) {
                completionTokens.accumulateAndGet(Math.max(0, chunk.completionTokens()), Math::max);
            }
            String content = chunk.content();
            if (content != null && !content.isEmpty()) {
                buffer.append(content);
                sink.send("delta", Map.of("content", content));
            }
        }

        private void onError(Throwable throwable) {
            if (finished.get()) {
                return;
            }
            int code;
            String message;
            if (throwable instanceof BizException biz) {
                int original = biz.getErrorCode().getCode();
                if (original == ErrorCode.LLM_ERROR.getCode() || original == ErrorCode.LLM_TIMEOUT.getCode()
                        || original == ErrorCode.INTERNAL_ERROR.getCode()) {
                    code = original;
                    message = biz.getMessage();
                } else {
                    log.warn("model stream biz error mapped to 50000, sessionId={}, originalCode={}, message={}",
                            plan.sessionId(), original, biz.getMessage());
                    code = ErrorCode.INTERNAL_ERROR.getCode();
                    message = INTERNAL_CHAT_ERROR;
                }
            } else if (isTimeout(throwable)) {
                code = ErrorCode.LLM_TIMEOUT.getCode();
                message = ErrorCode.LLM_TIMEOUT.getMessage();
            } else {
                code = ErrorCode.LLM_ERROR.getCode();
                message = ErrorCode.LLM_ERROR.getMessage();
            }
            log.warn("chat model stream failed, sessionId={}, error={}", plan.sessionId(),
                    throwable == null ? "unknown" : throwable.getClass().getSimpleName() + ": " + throwable.getMessage());
            finishError(code, message, true);
        }

        private void onComplete() {
            if (finished.get()) {
                return;
            }
            String raw = buffer.toString();
            if (raw.isBlank()) {
                finishError(ErrorCode.LLM_ERROR.getCode(), "模型未返回内容", true);
                return;
            }
            boolean blocked = ChatCompliance.isOutputBlocked(raw);
            String finalContent = blocked
                    ? ChatCompliance.refusal(false)
                    : ChatCompliance.withDisclaimer(raw);
            List<Map<String, Object>> references = blocked ? List.of() : buildReferences(hits, raw);
            finishSuccess(finalContent, blocked, references, promptTokens.get(), completionTokens.get(), true);
        }

        private void finishSuccess(String finalContent, boolean refused, List<Map<String, Object>> references,
                                   int prompt, int completion, boolean writeUsage) {
            if (!finished.compareAndSet(false, true)) {
                return;
            }
            long latency = latencyMs();
            ChatMessage message = assistant;
            if (message != null) {
                try {
                    ChatMessage updated = messageService.updateAssistantMessage(plan.sessionId(), plan.userId(),
                            message.getId(), finalContent, "success", null, prompt, completion, references);
                    if (updated == null) {
                        log.warn("assistant message {} was superseded before success save", message.getId());
                        finishPersistenceFailure(message, prompt, completion, latency, writeUsage);
                        return;
                    }
                } catch (Exception e) {
                    log.warn("save assistant message failed: {}", e.getMessage());
                    finishPersistenceFailure(message, prompt, completion, latency, writeUsage);
                    return;
                }
            }
            if (writeUsage) {
                usageLogger.record(plan.userId(), plan.sessionId(), message == null ? null : message.getId(),
                        plan.model(), prompt, completion, latency, "success", null);
            }
            if (references != null && !references.isEmpty()) {
                sink.send("reference", Map.of("items", references));
            }
            Map<String, Object> done = new LinkedHashMap<>();
            done.put("messageId", message == null ? null : message.getId());
            done.put("status", "success");
            done.put("model", plan.model());
            done.put("promptTokens", prompt);
            done.put("completionTokens", completion);
            done.put("latencyMs", latency);
            done.put("refused", refused);
            done.put("content", finalContent);
            sink.send("done", done);
            sink.complete();
        }

        private void finishPersistenceFailure(ChatMessage message, int prompt, int completion, long latency,
                                              boolean writeUsage) {
            if (writeUsage) {
                usageLogger.record(plan.userId(), plan.sessionId(), message == null ? null : message.getId(),
                        plan.model(), prompt, completion, latency, "error", "助手消息保存失败");
            }
            if (!sink.isClosed()) {
                Map<String, Object> event = new LinkedHashMap<>();
                event.put("code", ErrorCode.INTERNAL_ERROR.getCode());
                event.put("message", INTERNAL_CHAT_ERROR);
                sink.send("error", event);
            }
            sink.complete();
        }

        private void finishError(int code, String errorMessage, boolean writeUsage) {
            if (!finished.compareAndSet(false, true)) {
                return;
            }
            long latency = latencyMs();
            ChatMessage message = assistant;
            PartialOutput partial = sanitizePartial(buffer.toString());
            if (message != null) {
                try {
                    messageService.updateAssistantMessage(plan.sessionId(), plan.userId(), message.getId(),
                            partial.content(), "error", errorMessage, promptTokens.get(), completionTokens.get(),
                            partial.blocked() ? List.of() : null);
                } catch (Exception e) {
                    log.warn("save failed assistant message failed: {}", e.getMessage());
                }
            }
            if (writeUsage) {
                usageLogger.record(plan.userId(), plan.sessionId(), message == null ? null : message.getId(),
                        plan.model(), promptTokens.get(), completionTokens.get(), latency, "error", errorMessage);
            }
            if (!sink.isClosed()) {
                Map<String, Object> event = new LinkedHashMap<>();
                event.put("code", code);
                event.put("message", errorMessage);
                sink.send("error", event);
            }
            sink.complete();
        }

        /** 客户端断开/停止生成：取消订阅，已收内容按 aborted 落库并写 usage。 */
        private void abort() {
            if (!finished.compareAndSet(false, true)) {
                return;
            }
            Disposable current = subscription.get();
            if (current != null) {
                current.dispose();
            }
            ChatMessage message = assistant;
            PartialOutput partial = sanitizePartial(buffer.toString());
            if (message != null) {
                try {
                    messageService.updateAssistantMessage(plan.sessionId(), plan.userId(), message.getId(),
                            partial.content(), "aborted", "用户中止生成", promptTokens.get(),
                            completionTokens.get(), partial.blocked() ? List.of() : null);
                } catch (Exception e) {
                    log.warn("save aborted assistant message failed: {}", e.getMessage());
                }
            }
            if (modelInvoked.get()) {
                usageLogger.record(plan.userId(), plan.sessionId(), message == null ? null : message.getId(),
                        plan.model(), promptTokens.get(), completionTokens.get(), latencyMs(), "aborted", "用户中止生成");
            }
            sink.complete();
        }

        private void markAbortedMessage(ChatMessage message, String errorMessage) {
            try {
                messageService.updateAssistantMessage(plan.sessionId(), plan.userId(), message.getId(),
                        null, "aborted", errorMessage, 0, 0, null);
            } catch (Exception e) {
                log.warn("mark aborted assistant message failed: {}", e.getMessage());
            }
        }

        private PartialOutput sanitizePartial(String partial) {
            if (partial == null || partial.isBlank()) {
                return new PartialOutput(null, false);
            }
            if (ChatCompliance.isOutputBlocked(partial)) {
                return new PartialOutput(ChatCompliance.refusal(false), true);
            }
            return new PartialOutput(ChatCompliance.withDisclaimer(partial), false);
        }

        private long latencyMs() {
            return (System.nanoTime() - startNanos) / 1_000_000L;
        }
    }
}
