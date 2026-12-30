package edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.crypto.AesUtil;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.platform.PlatformConfigService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

class ModelCatalogParseTest {

    @SuppressWarnings("unchecked")
    private static ModelConfigService service(String modelsJson) {
        PlatformConfigService config = mock(PlatformConfigService.class);
        when(config.get("models")).thenReturn(modelsJson);
        ObjectProvider<UserModelConfigProvider> provider = mock(ObjectProvider.class);
        return new ModelConfigService(config, mock(AesUtil.class), provider);
    }

    @Test
    void toleratesExtraFieldsAndBlankNames() {
        List<ModelInfo> models = service(
                "[{\"name\":\"m1\",\"label\":\"M1\",\"vision\":true,\"tools\":false,\"extra\":1},{\"name\":\" \"}]")
                .listModels();
        assertThat(models).hasSize(1);
        assertThat(models.get(0).name()).isEqualTo("m1");
        assertThat(models.get(0).vision()).isTrue();
    }

    @Test
    void blankConfigReturnsEmptyList() {
        assertThat(service("").listModels()).isEmpty();
        assertThat(service(null).listModels()).isEmpty();
    }

    @Test
    void damagedJsonReturnsBusinessError() {
        assertThatThrownBy(() -> service("[{\"name\":").listModels())
                .isInstanceOf(BizException.class)
                .hasMessageContaining("平台模型目录");
    }
}