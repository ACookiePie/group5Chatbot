package edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.R;
import java.util.HashMap;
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
    public R<Map<String, Object>> list() {
        Map<String, Object> data = new HashMap<>();
        data.put("defaultModel", modelConfigService.defaultModel());
        data.put("models", modelConfigService.listModels());
        return R.ok(data);
    }
}