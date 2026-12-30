package edu.hebust.aldxxgcxy.scsx.group5.chatbot.settings;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.*;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.*;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.*;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/settings")
public class SettingController implements UserModelConfigProvider {
    private final JdbcTemplate db;
    private final ModelConfigService models;

    record Option(String alias, ModelParams params) {}
    record ServiceConfig(String id, String name, String baseUrl, boolean enabled,
                         String key, String mask, String model, ModelParams params, List<String> models, Map<String,Option> options) {
        ServiceConfig {
            if (models == null) models = model == null ? List.of() : List.of(model);
            if (options == null) options = new LinkedHashMap<>();
        }
    }
    record Settings(String theme, String active, List<ServiceConfig> services) {}
    record ThemeInput(String theme) {}

    private Settings read(long uid) {
        return db.query("select theme, ai_services from user_setting where user_id=?",
            rs -> {
                if (!rs.next()) return new Settings("system","",List.of());
                String json = rs.getString(2);
                if (json == null || json.isBlank()) return new Settings(rs.getString(1),"",List.of());
                if (json.startsWith("\"")) json = JsonUtil.parse(json,String.class);
                Settings saved = JsonUtil.parse(json,Settings.class);
                if (saved==null || saved.services()==null) throw new BizException(ErrorCode.STATE_ERROR,"模型配置格式错误");
                return new Settings(rs.getString(1), saved.active(), saved.services());
            }, uid);
    }

    private static ServiceConfig clean(ServiceConfig v) {
        return new ServiceConfig(v.id(), v.name(), "", v.enabled(), "", "", v.model(), null,
            v.models() == null ? List.of() : v.models(), Map.of());
    }

    @GetMapping
    public R<Settings> get(@CurrentUser LoginUser user) {
        Settings s = read(user.userId());
        return R.ok(new Settings(s.theme(), s.active(),
            s.services().stream().map(SettingController::clean).toList()));
    }

    private ServiceConfig activeService(long uid) {
        Settings s = read(uid);
        if (s.active() == null || s.active().isBlank()) return null;
        for (var v : s.services()) {
            if (v.enabled() && v.id().equals(s.active())) return v;
        }
        return null;
    }

    @Override
    public ModelConfig load(Long uid) { return null; }

    @Override
    public List<ModelInfo> chatModels(Long uid) {
        ServiceConfig active = activeService(uid);
        if (active == null) return null;
        List<String> checked = active.models() == null ? List.of() : active.models();
        return models.listModels().stream().filter(m -> checked.contains(m.name())).toList();
    }

    @Override
    public String chatDefaultModel(Long uid) {
        ServiceConfig active = activeService(uid);
        return active == null ? null : active.model();
    }

    private static void check(boolean ok,String message) {
        if (!ok) throw new BizException(ErrorCode.BAD_REQUEST,message);
    }

    private static boolean hasParams(ModelParams p) {
        return p!=null && (p.temperature()!=null || p.maxTokens()!=null
            || p.reasoningEffort()!=null || p.contextWindow()!=null);
    }

    @PutMapping("/theme")
    @Transactional
    public R<ThemeInput> updateTheme(@CurrentUser LoginUser user,@RequestBody(required = false) ThemeInput input) {
        String theme = input == null ? "" : Objects.toString(input.theme(), "");
        check(List.of("light","dark","system").contains(theme),"主题无效");
        db.update("insert into user_setting(user_id,theme) values(?,?) on duplicate key update theme=values(theme)",
            user.userId(),theme);
        return R.ok(new ThemeInput(theme));
    }

    @PutMapping
    @Transactional
    public R<Settings> save(@CurrentUser LoginUser user,@RequestBody Settings input) {
        check(List.of("light","dark","system").contains(Objects.toString(input.theme(),"")),"主题无效");
        check(input.services()!=null && input.services().size()<=30 && input.active()!=null,"服务配置无效");
        Map<String,ServiceConfig> old = new HashMap<>();
        read(user.userId()).services().forEach(v -> old.put(v.id(),v));
        List<ServiceConfig> saved = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        var available = models.listModels().stream().map(ModelInfo::name).toList();
        ServiceConfig active = null;
        for (var v : input.services()) {
            check(v!=null && v.id()!=null && v.id().matches("[a-zA-Z0-9_-]{1,64}") && ids.add(v.id())
                && v.name()!=null && !v.name().isBlank() && v.name().length()<=80,"服务名称或编号无效");
            check(!hasParams(v.params()),"模型参数由管理员在平台配置统一维护，个人设置不支持覆盖");
            Map<String,Option> incomingOptions = v.options() == null ? Map.of() : v.options();
            for (Option opt : incomingOptions.values()) {
                check(opt==null || ((opt.alias()==null || opt.alias().isBlank()) && !hasParams(opt.params())),
                    "个人服务不支持自定义模型别名或参数，请由管理员在平台配置维护");
            }
            var previous = old.get(v.id());
            List<String> incomingModels = v.models() == null ? List.of() : v.models();
            List<String> previousModels = previous == null || previous.models() == null ? List.of() : previous.models();
            if (previous != null && !v.enabled() && incomingModels.isEmpty()
                    && Collections.disjoint(previousModels, available)) {
                saved.add(new ServiceConfig(previous.id(), v.name(), "", false, "", "",
                    previous.model(), null, previousModels, Map.of()));
                continue;
            }
            check(v.model()!=null && incomingModels.contains(v.model()) && available.containsAll(incomingModels)
                && new HashSet<>(incomingModels).size()==incomingModels.size(),"请选择平台已启用的关联模型和默认模型");
            var item = new ServiceConfig(v.id(), v.name(), "", v.enabled(), "", "", v.model(), null,
                incomingModels, Map.of());
            saved.add(item);
            if (v.enabled() && v.id().equals(input.active())) active = item;
        }
        check(active!=null || input.active().isEmpty(),"默认服务已停用或不存在");
        db.update("""
            insert into user_setting(user_id,theme,ai_services) values(?,?,?)
            on duplicate key update theme=values(theme),ai_services=values(ai_services)
            """, user.userId(), input.theme(), JsonUtil.toJson(new Settings(input.theme(), input.active(), saved)));
        return get(user);
    }
}