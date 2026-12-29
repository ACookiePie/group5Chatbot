package edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.aspect.AuditLog;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.CurrentUser;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.LoginUser;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.R;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/assistant/actions")
@RequiredArgsConstructor
public class AssistantController {

    private final PendingActionService pendingActionService;

    @PostMapping("/{id}/confirm")
    @AuditLog(module = "ASSISTANT", action = "EXECUTE")
    public R<Map<String, Object>> confirm(@CurrentUser LoginUser user, @PathVariable Long id) {
        return R.ok(toData(pendingActionService.confirm(id, user.userId())));
    }

    @PostMapping("/{id}/reject")
    public R<Map<String, Object>> reject(@CurrentUser LoginUser user, @PathVariable Long id) {
        return R.ok(toData(pendingActionService.reject(id, user.userId())));
    }

    private static Map<String, Object> toData(PendingAction action) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("actionId", action.getId());
        data.put("status", action.getStatus());
        data.put("resultJson", action.getResultJson());
        return data;
    }
}
