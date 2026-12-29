package edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;

public record UpdatePlatformConfigRequest(
        @Size(max = 100, message = "默认模型不能超过 100 字")
        String defaultModel,

        List<@Valid ModelOption> models,

        Boolean registerEnabled,

        @Size(max = 500, message = "平台 base_url 不能超过 500 字")
        String platformBaseUrl,

        @Size(max = 500, message = "API Key 不能超过 500 字")
        String apiKey,

        Boolean clearPlatformApiKey
) {
}
