package edu.hebust.aldxxgcxy.scsx.group5.chatbot.settings;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.CurrentUser;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.LoginUser;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.JsonUtil;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.R;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm.ModelConfig;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm.ModelConfigService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm.ModelInfo;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm.ModelParams;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm.UserModelConfigProvider;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/settings")
public class SettingController implements UserModelConfigProvider {

    private final JdbcTemplate db;
    private final ModelConfigService models;

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ServiceConfig(String id, String name, boolean enabled, String model,
                         List<String> models,
                         @JsonInclude(JsonInclude.Include.NON_NULL) ModelParams params,
                         @JsonInclude(JsonInclude.Include.NON_NULL) Map<String, Object> options) {
        ServiceConfig {
            id = id == null ? "" : id;
            name = name == null ? "" : name;
            model = model == null ? "" : model;
            if (models == null) {
                models = model.isBlank() ? List.of() : List.of(model);
            } else {
                models = models.stream().filter(v -> v != null && !v.isBlank()).distinct().toList();
            }
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Settings(String theme, String active, List<ServiceConfig> services) {}

    record ThemeInput(String theme) {}

    private Settings read(long uid) {
        return db.query("select theme,ai_services from user_setting where user_id=?",
                rs -> {
                    if (!rs.next()) return new Settings("system", "", List.of());
                    String theme = Objects.toString(rs.getString(1), "system");
                    String json = rs.getString(2);
                    if (json == null || json.isBlank()) return new Settings(theme, "", List.of());
                    if (json.startsWith("\"")) json = JsonUtil.parse(json, String.class);
                    Settings saved = JsonUtil.parse(json, Settings.class);
                    if (saved == null || saved.services() == null) {
                        throw new BizException(ErrorCode.STATE_ERROR, "模型配置格式错误");
                    }
                    String active = Objects.toString(saved.active(), "");
                    List<ServiceConfig> services = saved.services().stream()
                            .filter(Objects::nonNull)
                            .map(v -> new ServiceConfig(v.id(), v.name(), v.enabled(), v.model(), v.models(), null, null))
                            .toList();
                    return new Settings(theme, active, services);
                }, uid);
    }

    @GetMapping
    public R<Settings> get(@CurrentUser LoginUser user) {
        return R.ok(read(user.userId()));
    }

    @Override
    public ModelConfig load(Long uid) {
        return null;
    }

    @Override
    public List<ModelInfo> chatModels(Long uid) {
        if (uid == null) return null;
        Settings s = read(uid);
        ServiceConfig active = s.services().stream()
                .filter(v -> v.enabled() && v.id().equals(s.active()))
                .findFirst().orElse(null);
        if (active == null) return null;
        return active.models().stream()
                .map(name -> new ModelInfo(name, name, false, false))
                .toList();
    }

    @Override
    public String chatDefaultModel(Long uid) {
        if (uid == null) return null;
        Settings s = read(uid);
        return s.services().stream()
                .filter(v -> v.enabled() && v.id().equals(s.active()))
                .map(ServiceConfig::model)
                .filter(v -> v != null && !v.isBlank())
                .findFirst().orElse(null);
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new BizException(ErrorCode.BAD_REQUEST, message);
    }

    @PutMapping("/theme")
    @Transactional
    public R<ThemeInput> updateTheme(@CurrentUser LoginUser user, @RequestBody(required = false) ThemeInput input) {
        String theme = input == null ? "" : Objects.toString(input.theme(), "");
        check(List.of("light", "dark", "system").contains(theme), "主题无效");
        db.update("insert into user_setting(user_id,theme) values(?,?) on duplicate key update theme=values(theme)",
                user.userId(), theme);
        return R.ok(new ThemeInput(theme));
    }

    @PutMapping
    @Transactional
    public R<Settings> save(@CurrentUser LoginUser user, @RequestBody Settings input) {
        check(input != null, "请求体不能为空");
        String theme = Objects.toString(input.theme(), "");
        check(List.of("light", "dark", "system").contains(theme), "主题无效");
        check(input.services() != null && input.services().size() <= 30 && input.active() != null, "服务配置无效");
        Set<String> available = new HashSet<>(models.listModels().stream().map(ModelInfo::name).toList());
        List<ServiceConfig> saved = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (ServiceConfig v : input.services()) {
            check(v != null && v.id().matches("[a-zA-Z0-9_-]{1,64}") && ids.add(v.id()), "服务名称或编号无效");
            check(!v.name().isBlank() && v.name().length() <= 80, "服务名称或编号无效");
            check(v.params() == null && (v.options() == null || v.options().isEmpty()),
                    "模型参数由平台统一维护，个人无需配置参数");
            List<String> incoming = v.models();
            check(incoming.size() <= 100 && available.containsAll(incoming), "请选择平台已启用的模型");
            String model = v.model();
            if (incoming.isEmpty()) {
                check(!v.enabled(), "已启用的方案至少勾选一个模型");
                model = "";
            } else if (model.isBlank()) {
                model = incoming.get(0);
            }
            check(incoming.contains(model), "默认模型必须是已勾选的模型");
            saved.add(new ServiceConfig(v.id(), v.name().trim(), v.enabled(), model, incoming, null, null));
        }
        String active = input.active();
        if (active.isEmpty()) {
            // 不使用个人方案，回退平台模型目录
        } else {
            check(saved.stream().anyMatch(v -> v.enabled() && v.id().equals(active) && !v.models().isEmpty()),
                    "默认方案已停用或不存在");
        }
        db.update("""
            insert into user_setting(user_id,theme,ai_services) values(?,?,?)
            on duplicate key update theme=values(theme),ai_services=values(ai_services)
            """, user.userId(), theme, JsonUtil.toJson(new Settings(theme, active, saved)));
        return get(user);
    }
}
