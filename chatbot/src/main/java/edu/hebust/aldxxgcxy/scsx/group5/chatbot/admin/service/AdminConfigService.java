package edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.service;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.dto.ModelOption;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.dto.PlatformConfigResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.dto.UpdatePlatformConfigRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.crypto.AesUtil;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.crypto.MaskUtil;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.platform.PlatformConfigService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.JsonUtil;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm.PublicEndpoint;
import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import tools.jackson.core.type.TypeReference;

@Service
@RequiredArgsConstructor
public class AdminConfigService {

    private static final String KEY_DEFAULT_MODEL = "default_model";
    private static final String KEY_MODELS = "models";
    private static final String KEY_REGISTER_ENABLED = "register_enabled";
    private static final String KEY_BASE_URL = "platform_base_url";
    private static final String KEY_API_KEY_ENC = "platform_api_key_enc";
    private static final String KEY_API_KEY_MASK = "platform_api_key_mask";

    private static final List<String> REASONING_LEVELS =
            List.of("off", "minimal", "low", "medium", "high", "xhigh", "max");
    private static final TypeReference<List<ModelOption>> MODEL_LIST = new TypeReference<>() {
    };

    private final PlatformConfigService platformConfigService;
    private final AesUtil aesUtil;

    public PlatformConfigResponse get() {
        String defaultModel = platformConfigService.getOrDefault(KEY_DEFAULT_MODEL, "");
        List<ModelOption> models = parseModels(platformConfigService.get(KEY_MODELS));
        boolean registerEnabled = !"false".equalsIgnoreCase(
                platformConfigService.getOrDefault(KEY_REGISTER_ENABLED, "true").trim());
        String baseUrl = platformConfigService.getOrDefault(KEY_BASE_URL, "");
        boolean configured = hasText(platformConfigService.get(KEY_API_KEY_ENC));
        String masked = platformConfigService.getOrDefault(KEY_API_KEY_MASK, "");
        if (configured && masked.isBlank()) {
            masked = "****";
        }
        return new PlatformConfigResponse(defaultModel, models, registerEnabled, baseUrl, masked, configured);
    }

    @Transactional(rollbackFor = Exception.class)
    public PlatformConfigResponse update(UpdatePlatformConfigRequest request, Long operatorId) {
        if (request == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请求体不能为空");
        }
        String currentDefault = platformConfigService.getOrDefault(KEY_DEFAULT_MODEL, "");
        List<ModelOption> currentModels = parseModels(platformConfigService.get(KEY_MODELS));

        List<ModelOption> effectiveModels = request.models() == null
                ? currentModels
                : normalizeModels(request.models());
        String effectiveDefault = request.defaultModel() == null
                ? currentDefault
                : request.defaultModel().trim();
        if (!effectiveDefault.isBlank()
                && effectiveModels.stream().noneMatch(m -> m.name().equals(effectiveDefault)
                        && Boolean.TRUE.equals(m.enabled()))) {
            throw new BizException(ErrorCode.BAD_REQUEST, "平台默认模型必须在平台已启用的模型目录中");
        }

        if (request.models() != null) {
            platformConfigService.set(KEY_MODELS, JsonUtil.toJson(effectiveModels), operatorId);
        }
        if (request.defaultModel() != null) {
            platformConfigService.set(KEY_DEFAULT_MODEL, effectiveDefault, operatorId);
        }
        if (request.registerEnabled() != null) {
            platformConfigService.set(KEY_REGISTER_ENABLED, request.registerEnabled() ? "true" : "false", operatorId);
        }
        if (request.platformBaseUrl() != null) {
            String baseUrl = request.platformBaseUrl().trim();
            if (!baseUrl.isEmpty() && !isHttpUrl(baseUrl)) {
                throw new BizException(ErrorCode.BAD_REQUEST, "平台 base_url 必须以 http:// 或 https:// 开头");
            }
            platformConfigService.set(KEY_BASE_URL, baseUrl, operatorId);
        }
        if (Boolean.TRUE.equals(request.clearPlatformApiKey())) {
            platformConfigService.set(KEY_API_KEY_ENC, "", operatorId);
            platformConfigService.set(KEY_API_KEY_MASK, "", operatorId);
        } else if (request.apiKey() != null && !request.apiKey().isBlank()) {
            String key = request.apiKey().trim();
            platformConfigService.set(KEY_API_KEY_ENC, aesUtil.encrypt(key), operatorId);
            platformConfigService.set(KEY_API_KEY_MASK, MaskUtil.maskSecret(key), operatorId);
        }
        return get();
    }

    public List<String> fetchModels(String baseUrl, String apiKey) {
        String url = baseUrl == null ? "" : baseUrl.trim();
        if (url.isEmpty()) {
            url = platformConfigService.getOrDefault(KEY_BASE_URL, "").trim();
        }
        if (url.isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请先填写平台模型 base_url");
        }
        String key = apiKey == null ? "" : apiKey.trim();
        if (key.isEmpty()) {
            String encrypted = platformConfigService.get(KEY_API_KEY_ENC);
            if (hasText(encrypted)) {
                key = aesUtil.decrypt(encrypted);
            }
        }
        if (key.isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请先填写平台 API Key");
        }
        if (!isHttpUrl(url)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "平台 base_url 必须以 http:// 或 https:// 开头");
        }
        String normalized = url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
        List<String> endpoints = normalized.endsWith("/v1")
                ? List.of(normalized + "/models")
                : List.of(normalized + "/models", normalized + "/v1/models");
        OkHttpClient client = PublicEndpoint.client(Duration.ofSeconds(10));
        String lastError = null;
        for (String endpoint : endpoints) {
            try {
                URI uri = URI.create(endpoint);
                PublicEndpoint.resolve(uri.getHost());
                Request request = new Request.Builder().url(endpoint)
                        .header("Authorization", "Bearer " + key)
                        .header("Accept", "application/json").get().build();
                try (Response response = client.newCall(request).execute()) {
                    String body = response.body() == null ? "" : response.body().string();
                    if (!response.isSuccessful()) {
                        lastError = "上游返回 " + response.code();
                        continue;
                    }
                    Matcher matcher = Pattern.compile("\"id\"\\s*:\\s*\"([^\"]+)\"").matcher(body);
                    java.util.LinkedHashSet<String> names = new java.util.LinkedHashSet<>();
                    while (matcher.find()) {
                        names.add(matcher.group(1));
                    }
                    if (!names.isEmpty()) {
                        return new ArrayList<>(names);
                    }
                    lastError = "上游未返回模型列表";
                }
            } catch (Exception e) {
                lastError = e.getMessage() == null ? "拉取失败" : e.getMessage();
            }
        }
        throw new BizException(ErrorCode.BAD_REQUEST, "拉取模型列表失败：" + (lastError == null ? "请检查地址与密钥" : lastError));
    }

    private static List<ModelOption> normalizeModels(List<ModelOption> models) {
        if (models == null) {
            return List.of();
        }
        List<ModelOption> result = new ArrayList<>(models.size());
        Set<String> names = new HashSet<>();
        for (ModelOption option : models) {
            if (option == null) {
                throw new BizException(ErrorCode.BAD_REQUEST, "模型配置不能为空");
            }
            String name = option.name() == null ? "" : option.name().trim();
            String label = option.label() == null ? "" : option.label().trim();
            if (name.isEmpty() || name.length() > 100) {
                throw new BizException(ErrorCode.BAD_REQUEST, "模型名不能为空且不超过 100 字");
            }
            if (label.isEmpty() || label.length() > 100) {
                throw new BizException(ErrorCode.BAD_REQUEST, "模型显示名不能为空且不超过 100 字");
            }
            if (!names.add(name)) {
                throw new BizException(ErrorCode.BAD_REQUEST, "模型名不能重复: " + name);
            }
            String alias = option.alias() == null ? "" : option.alias().trim();
            if (alias.length() > 64) {
                throw new BizException(ErrorCode.BAD_REQUEST, "模型别名不能超过 64 字");
            }
            Double temperature = option.temperature();
            if (temperature != null && (temperature < 0 || temperature > 2)) {
                throw new BizException(ErrorCode.BAD_REQUEST, "温度范围为 0 到 2");
            }
            Integer maxTokens = option.maxTokens();
            if (maxTokens != null && (maxTokens <= 0 || maxTokens > 32768)) {
                throw new BizException(ErrorCode.BAD_REQUEST, "最大输出长度需在 1 到 32768 之间");
            }
            Integer contextWindow = option.contextWindow();
            if (contextWindow != null && contextWindow <= 0) {
                throw new BizException(ErrorCode.BAD_REQUEST, "上下文窗口必须大于 0");
            }
            if (maxTokens != null && contextWindow != null && maxTokens > contextWindow) {
                throw new BizException(ErrorCode.BAD_REQUEST, "最大输出不能超过上下文窗口");
            }
            String reasoning = option.reasoningEffort() == null ? "" : option.reasoningEffort().trim();
            if (!reasoning.isEmpty() && !REASONING_LEVELS.contains(reasoning)) {
                throw new BizException(ErrorCode.BAD_REQUEST, "思考等级无效");
            }
            boolean enabled = option.enabled() == null || option.enabled();
            result.add(new ModelOption(name, label, Boolean.TRUE.equals(option.vision()),
                    Boolean.TRUE.equals(option.tools()), alias, enabled, temperature, maxTokens,
                    reasoning.isEmpty() ? null : reasoning, contextWindow));
        }
        return result;
    }

    private static List<ModelOption> parseModels(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        List<ModelOption> parsed = JsonUtil.parseList(json, MODEL_LIST);
        if (parsed == null) {
            return List.of();
        }
        List<ModelOption> result = new ArrayList<>();
        for (ModelOption m : parsed) {
            if (m == null) continue;
            result.add(new ModelOption(m.name(), m.label(), Boolean.TRUE.equals(m.vision()),
                    Boolean.TRUE.equals(m.tools()), m.alias() == null ? "" : m.alias(),
                    m.enabled() == null || m.enabled(), m.temperature(), m.maxTokens(),
                    m.reasoningEffort(), m.contextWindow()));
        }
        return result;
    }

    private static boolean isHttpUrl(String url) {
        String lower = url.toLowerCase(Locale.ROOT);
        return lower.startsWith("http://") || lower.startsWith("https://");
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
