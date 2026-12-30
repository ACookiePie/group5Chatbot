package edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.crypto;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MaskUtilTest {

    @Test
    void masksSecretsContainingEscapedQuotes() {
        String json = "{\"password\":\"ab\\\"cd123\",\"apiKey\":\"key\\\"tail\"}";

        String masked = MaskUtil.maskJson(json);

        assertEquals("{\"password\":\"***\",\"apiKey\":\"***\"}", masked);
        assertFalse(masked.contains("cd123"));
        assertFalse(masked.contains("tail"));
    }

    @Test
    void masksPasswordVariantsAndKeepsNonSecretFields() {
        String json = "{\"oldPassword\":\"Old12345\",\"newPassword\":\"New\\\"45678\",\"username\":\"13800001234\"}";

        String masked = MaskUtil.maskJson(json);

        assertTrue(masked.contains("\"oldPassword\":\"***\""));
        assertTrue(masked.contains("\"newPassword\":\"***\""));
        assertFalse(masked.contains("Old12345"));
        assertFalse(masked.contains("45678"));
        assertTrue(masked.contains("\"username\":\"138****1234\""));
    }
}
