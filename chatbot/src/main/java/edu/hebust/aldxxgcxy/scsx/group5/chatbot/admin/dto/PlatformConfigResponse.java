package edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.dto;

import java.util.List;

public record PlatformConfigResponse(
        String defaultModel,
        List<ModelOption> models,
        boolean registerEnabled,
        String platformBaseUrl,
        String platformApiKeyMasked,
        boolean platformApiKeyConfigured
) {
}
