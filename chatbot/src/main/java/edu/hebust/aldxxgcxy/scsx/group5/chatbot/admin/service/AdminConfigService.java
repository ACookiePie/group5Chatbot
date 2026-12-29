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
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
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
                && effectiveModels.stream().noneMatch(m -> m.name().equals(effectiveDefault))) {
            throw new BizException(ErrorCode.BAD_REQUEST, "默认模型必须在可用模型列表中");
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
            result.add(new ModelOption(name, label,
                    Boolean.TRUE.equals(option.vision()), Boolean.TRUE.equals(option.tools())));
        }
        return result;
    }

    private static List<ModelOption> parseModels(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        List<ModelOption> parsed = JsonUtil.parseList(json, MODEL_LIST);
        return parsed == null ? List.of() : parsed;
    }

    private static boolean isHttpUrl(String url) {
        String lower = url.toLowerCase(Locale.ROOT);
        return lower.startsWith("http://") || lower.startsWith("https://");
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
