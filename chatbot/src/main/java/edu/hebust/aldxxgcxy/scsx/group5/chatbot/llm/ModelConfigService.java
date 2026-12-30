package edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.crypto.AesUtil;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.platform.PlatformConfigService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.JsonUtil;
import java.util.List;
import java.util.Objects;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;

@Slf4j
@Service
public class ModelConfigService {

    private final PlatformConfigService platformConfigService;
    private final AesUtil aesUtil;
    private final ObjectProvider<UserModelConfigProvider> userConfigProvider;

    @Value("${app.llm.base-url:}")
    private String envBaseUrl;
    @Value("${app.llm.api-key:}")
    private String envApiKey;
    @Value("${app.llm.default-model:}")
    private String envDefaultModel;

    public ModelConfigService(PlatformConfigService platformConfigService, AesUtil aesUtil,
                              ObjectProvider<UserModelConfigProvider> userConfigProvider) {
        this.platformConfigService = platformConfigService;
        this.aesUtil = aesUtil;
        this.userConfigProvider = userConfigProvider;
    }

    public ModelConfig resolve(Long userId, String requestedModel) {
        List<ModelInfo> available = chatModels(userId);
        if (available.isEmpty()) {
            throw new BizException(ErrorCode.LLM_NOT_CONFIGURED, "当前没有可用模型，请前往偏好设置勾选平台已启用的模型");
        }
        String model = requestedModel == null ? "" : requestedModel.trim();
        if (model.isEmpty()) {
            model = Objects.toString(chatDefaultModel(userId, available), "");
        }
        if (model.isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "当前模型不可用，请在偏好设置中重新选择模型");
        }
        final String target = model;
        ModelInfo info = available.stream().filter(item -> target.equals(item.name())).findFirst()
                .orElseThrow(() -> new BizException(ErrorCode.BAD_REQUEST, "当前模型不可用，请在偏好设置中重新选择模型"));
        String baseUrl = platformConfigService.get("platform_base_url");
        if (isBlank(baseUrl)) {
            baseUrl = envBaseUrl;
        }
        String apiKey = null;
        String encrypted = platformConfigService.get("platform_api_key_enc");
        if (!isBlank(encrypted)) {
            apiKey = aesUtil.decrypt(encrypted);
        }
        if (isBlank(apiKey)) {
            apiKey = envApiKey;
        }
        if (isBlank(baseUrl) || isBlank(apiKey)) {
            throw new BizException(ErrorCode.LLM_NOT_CONFIGURED);
        }
        return new ModelConfig(baseUrl, apiKey, target, info.toParams());
    }

    public String defaultModel() {
        String platformDefault = platformConfigService.get("default_model");
        if (!isBlank(platformDefault)) {
            return platformDefault;
        }
        return isBlank(envDefaultModel) ? null : envDefaultModel;
    }

    public List<ModelInfo> listModels() {
        String json = platformConfigService.get("models");
        if (isBlank(json)) {
            return List.of();
        }
        try {
            List<ModelInfo> models = JsonUtil.parseListStrict(json, new TypeReference<List<ModelInfo>>() {
            });
            if (models == null) {
                return List.of();
            }
            return models.stream()
                    .filter(item -> item != null && item.name() != null && !item.name().isBlank())
                    .filter(ModelInfo::enabledOrDefault)
                    .toList();
        } catch (Exception e) {
            log.error("platform_config.models 解析失败: {}", e.getMessage());
            throw new BizException(ErrorCode.STATE_ERROR, "平台模型目录配置格式错误，请联系管理员检查平台配置");
        }
    }

    public List<ModelInfo> chatModels(Long userId) {
        List<ModelInfo> enabled = listModels();
        UserModelConfigProvider provider = userConfigProvider.getIfAvailable();
        if (provider == null || userId == null) {
            return enabled;
        }
        List<ModelInfo> chosen = provider.chatModels(userId);
        if (chosen == null) {
            return enabled;
        }
        java.util.Set<String> names = chosen.stream()
                .filter(item -> item != null && item.name() != null)
                .map(ModelInfo::name)
                .collect(java.util.stream.Collectors.toSet());
        return enabled.stream().filter(item -> names.contains(item.name())).toList();
    }

    public String chatDefaultModel(Long userId, List<ModelInfo> available) {
        List<ModelInfo> models = available == null ? List.of() : available;
        UserModelConfigProvider provider = userConfigProvider.getIfAvailable();
        if (provider != null && userId != null) {
            String chosen = provider.chatDefaultModel(userId);
            if (!isBlank(chosen) && models.stream().anyMatch(item -> chosen.equals(item.name()))) {
                return chosen;
            }
        }
        String platformDefault = defaultModel();
        if (!isBlank(platformDefault) && models.stream().anyMatch(item -> platformDefault.equals(item.name()))) {
            return platformDefault;
        }
        return models.isEmpty() ? null : models.get(0).name();
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
