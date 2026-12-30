package edu.hebust.aldxxgcxy.scsx.group5.chatbot.settings;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.*;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.*;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.*;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import lombok.RequiredArgsConstructor;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.crypto.AesUtil;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import org.springframework.transaction.annotation.Transactional;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/settings")
public class SettingController implements UserModelConfigProvider {
    private static final int MAX_API_KEY_BYTES = 320;

    private final JdbcTemplate db;
    private final AesUtil aes;
    private final ModelConfigService models;

    record Option(String alias, ModelParams params) {}
    record ServiceConfig(String id, String name, String baseUrl, boolean enabled,
                         String key, String mask, String model, ModelParams params, List<String> models, Map<String,Option> options) {
        // Older settings stored just the default model.
        ServiceConfig {
            if (models == null) models = model == null ? List.of() : List.of(model);
            if (options == null) {
                options = new LinkedHashMap<>();
                if (model != null) options.put(model,new Option("",params));
            }
        }
    }
    record Settings(String theme, String active, List<ServiceConfig> services) {}
    record ThemeInput(String theme) {}

    private Settings read(long uid) {
        return db.query("select theme,ai_services,default_model,api_key_enc,api_key_mask,base_url from user_setting where user_id=?",
            rs -> {
                if (!rs.next()) return new Settings("system","",List.of());
                String json = rs.getString(2);
                if (json != null && !json.isBlank()) {
                    if (json.startsWith("\"")) json = JsonUtil.parse(json,String.class);
                    Settings saved = JsonUtil.parse(json,Settings.class);
                    if (saved==null || saved.services()==null) throw new BizException(ErrorCode.STATE_ERROR,"模型配置格式错误");
                    return new Settings(rs.getString(1),saved.active(),saved.services());
                }
                if (rs.getString(4).isBlank()) return new Settings(rs.getString(1),"",List.of());
                return new Settings(rs.getString(1),"legacy",List.of(new ServiceConfig("legacy","个人服务",
                    rs.getString(6),true,rs.getString(4),rs.getString(5),rs.getString(3),null,null,null)));
            },uid);
    }

    @GetMapping
    public R<Settings> get(@CurrentUser LoginUser user) {
        Settings s = read(user.userId());
        return R.ok(new Settings(s.theme(),s.active(),s.services().stream().map(v ->
            new ServiceConfig(v.id(),v.name(),v.baseUrl(),v.enabled(),"",v.mask(),v.model(),v.params(),v.models(),v.options())).toList()));
    }

    private boolean allowed(String model) {
        return models.listModels().stream().anyMatch(m -> m.name().equals(model));
    }

    @Override
    public ModelConfig load(Long uid) { return load(uid,null); }

    @Override
    public ModelConfig load(Long uid, String requested) {
        Settings s = read(uid);
        for (var v : s.services()) {
            if (v.enabled() && v.id().equals(s.active()) && !v.key().isBlank()
                && !v.baseUrl().isBlank() && allowed(v.model())) {
                String target = requested==null || requested.isBlank() ? v.model() : requested;
                check(v.models().contains(target) && allowed(target),"当前服务未关联该模型");
                Option option = v.options().get(target);
                return new ModelConfig(v.baseUrl(),aes.decrypt(v.key()),target,option==null ? null : option.params(),true);
            }
        }
        return null;
    }

    private static void check(boolean ok,String message) {
        if (!ok) throw new BizException(ErrorCode.BAD_REQUEST,message);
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
            var previous = old.get(v.id());
            List<String> incomingModels = v.models() == null ? List.of() : v.models();
            Map<String,Option> incomingOptions = v.options() == null ? Map.of() : v.options();
            List<String> previousModels = previous == null || previous.models() == null ? List.of() : previous.models();
            // Keep a dormant service and its encrypted key when all its models disappear.
            // Only the stored configuration can be retained, never a client-supplied model.
            if (previous != null && !v.enabled() && incomingModels.isEmpty()
                    && Collections.disjoint(previousModels, available)
                    && Objects.equals(previous.baseUrl(), v.baseUrl())
                    && Objects.toString(v.key(),"").isBlank()) {
                saved.add(new ServiceConfig(previous.id(),v.name(),previous.baseUrl(),false,
                    previous.key(),previous.mask(),previous.model(),previous.params(),previousModels,previous.options()));
                continue;
            }
            check(v.model()!=null && incomingModels.contains(v.model()) && available.containsAll(incomingModels)
                && new HashSet<>(incomingModels).size()==incomingModels.size(),"请选择平台已启用的关联模型和默认模型");
            boolean unchangedBaseUrl = previous != null && Objects.equals(previous.baseUrl(), v.baseUrl());
            try {
                URI uri = URI.create(v.baseUrl());
                check("https".equals(uri.getScheme()) && uri.getHost()!=null && uri.getUserInfo()==null
                    && uri.getQuery()==null && uri.getFragment()==null && v.baseUrl().length()<=255,"请填写 HTTPS 服务地址");
                if (!unchangedBaseUrl) PublicEndpoint.resolve(uri.getHost());
            } catch (IllegalArgumentException | java.net.UnknownHostException | NullPointerException ex) {
                throw new BizException(ErrorCode.BAD_REQUEST,"服务地址无效");
            }
            check(incomingModels.containsAll(incomingOptions.keySet()),"存在未关联的模型参数");
            for (Option opt : incomingOptions.values()) {
                check(opt!=null && (opt.alias()==null || opt.alias().length()<=64),"模型别名最多64个字符");
                validateParams(opt.params());
            }
            Option selected = incomingOptions.get(v.model());
            ModelParams p = selected==null ? null : selected.params();
            String key = Objects.toString(v.key(),"").trim();
            String mask;
            if (key.isEmpty()) {
                check(previous!=null && previous.baseUrl().equals(v.baseUrl()),"新增服务或修改地址后请填写密钥");
                key = previous.key();
                mask = previous.mask();
            } else {
                check(key.getBytes(StandardCharsets.UTF_8).length<=MAX_API_KEY_BYTES,"密钥不能超过 320 字节");
                mask = "****" + (key.length()>8 ? key.substring(key.length()-4) : "");
                key = aes.encrypt(key);
                check(key.length() <= 500, "密钥加密后过长，请使用更短的密钥");
            }
            var item = new ServiceConfig(v.id(),v.name(),v.baseUrl(),v.enabled(),key,mask,v.model(),p,incomingModels,incomingOptions);
            saved.add(item);
            if (v.enabled() && v.id().equals(input.active())) active = item;
        }
        check(active!=null || input.active().isEmpty(),"默认服务已停用或不存在");
        db.update("""
            insert into user_setting(user_id,theme,ai_services,default_model,base_url,api_key_enc,api_key_mask)
            values(?,?,?,?,?,?,?) on duplicate key update theme=values(theme),ai_services=values(ai_services),
            default_model=values(default_model),base_url=values(base_url),api_key_enc=values(api_key_enc),api_key_mask=values(api_key_mask)
            """,user.userId(),input.theme(),JsonUtil.toJson(new Settings(input.theme(),input.active(),saved)),
            active==null?"":active.model(),active==null?"":active.baseUrl(),active==null?"":active.key(),active==null?"":active.mask());
        return get(user);
    }
    private static void validateParams(ModelParams p) {
        if (p!=null) {
            check(p.temperature()==null || p.temperature()>=0 && p.temperature()<=2,"温度范围为 0 到 2");
            check((p.maxTokens()==null || p.maxTokens()>0 && p.maxTokens()<=32768) && (p.contextWindow()==null || p.contextWindow()>0)
                && (p.maxTokens()==null || p.contextWindow()==null || p.maxTokens()<=p.contextWindow()),"输出或上下文长度无效");
            check(p.reasoningEffort()==null || List.of("off","minimal","low","medium","high","xhigh","max")
                .contains(p.reasoningEffort()),"思考等级无效");
        }
    }
}
