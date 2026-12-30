package edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.CurrentUser;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.LoginUser;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.R;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/models")
@RequiredArgsConstructor
public class ModelController {

    private final ModelConfigService modelConfigService;

    @GetMapping
    public R<Map<String, Object>> list(@CurrentUser LoginUser user) {
        List<ModelInfo> available = modelConfigService.chatModels(user.userId());
        Map<String, Object> data = new HashMap<>();
        data.put("defaultModel", modelConfigService.chatDefaultModel(user.userId(), available));
        data.put("models", available);
        return R.ok(data);
    }

    @GetMapping("/catalog")
    public R<Map<String, Object>> catalog() {
        Map<String, Object> data = new HashMap<>();
        data.put("models", modelConfigService.listModels());
        return R.ok(data);
    }
}