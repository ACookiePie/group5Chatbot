package edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.crypto.AesUtil;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.platform.PlatformConfigService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.JsonUtil;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;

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
        String baseUrl = null;
        String apiKey = null;
        String model = null;
        ModelParams params = null;
        UserModelConfigProvider provider = userConfigProvider.getIfAvailable();
        if (provider != null && userId != null) {
            ModelConfig userConfig = provider.load(userId, requestedModel);
            if (userConfig != null) {
                if (userConfig.personal()) return userConfig;
                baseUrl = userConfig.baseUrl();
                apiKey = userConfig.apiKey();
                model = userConfig.model();
                params = userConfig.params();
            }
        }
        if (isBlank(baseUrl)) {
            baseUrl = platformConfigService.get("platform_base_url");
        }
        if (isBlank(baseUrl)) {
            baseUrl = envBaseUrl;
        }
        if (isBlank(apiKey)) {
            String encrypted = platformConfigService.get("platform_api_key_enc");
            if (!isBlank(encrypted)) {
                apiKey = aesUtil.decrypt(encrypted);
            }
        }
        if (isBlank(apiKey)) {
            apiKey = envApiKey;
        }
        if (!isBlank(requestedModel)) {
            model = requestedModel;
        } else if (isBlank(model)) {
            model = defaultModel();
        }
        if (isBlank(baseUrl) || isBlank(apiKey) || isBlank(model)) {
            throw new BizException(ErrorCode.LLM_NOT_CONFIGURED);
        }
        return new ModelConfig(baseUrl, apiKey, model, params);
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
        return JsonUtil.parseList(json, new TypeReference<List<ModelInfo>>() {
        });
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
