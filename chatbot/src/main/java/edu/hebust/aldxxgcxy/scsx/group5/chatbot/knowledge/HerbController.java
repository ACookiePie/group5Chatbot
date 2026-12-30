package edu.hebust.aldxxgcxy.scsx.group5.chatbot.knowledge;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.*;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.*;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.*;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm.*;

import java.util.*;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.aspect.AuditLog;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;

@RestController
@RequiredArgsConstructor
public class HerbController {
    private final JdbcTemplate db;

    public record Item(String name, String alias, String category, String nature, String meridian, String effects,
                       String notes, String contraindication, String source, Boolean status, String tags) {
        public Item {
            name = InputText.clean(name);
            alias = InputText.clean(alias);
            category = InputText.clean(category);
            nature = InputText.clean(nature);
            meridian = InputText.clean(meridian);
            effects = InputText.clean(effects);
            notes = InputText.clean(notes);
            contraindication = InputText.clean(contraindication);
            source = InputText.clean(source);
            tags = InputText.clean(tags);
        }
    }

    private static final String SELECT = "select id,name as name,alias as alias,category as category,nature as nature,meridian as meridian,effects as effects,notes as notes,contraindication as contraindication,source as source,status as status,(select group_concat(t.name separator '|') from herb_tag t join herb_knowledge_tag r on t.id=r.tag_id where r.knowledge_id=h.id) tags from herb_knowledge h where deleted=0";
    private static final String PUBLIC = " and status=1";
    private static final String ORDER = " order by id desc";

    @GetMapping("/api/knowledge")
    public R<?> visible() {
        return R.ok(db.queryForList(SELECT + PUBLIC + ORDER));
    }

    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @GetMapping("/api/admin/knowledge")
    public R<?> all() {
        return R.ok(db.queryForList(SELECT + ORDER));
    }

    @GetMapping("/api/knowledge/{id}")
    public R<?> detail(@PathVariable long id) {
        return R.ok(db.queryForList(SELECT + PUBLIC + " and id=?", id).stream().findFirst()
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND)));
    }

    private boolean tooLong(String s, int limit) {
        return s != null && s.length() > limit;
    }

    private void tags(long id, String names) {
        db.update("delete from herb_knowledge_tag where knowledge_id=?", id);
        for (String tag : new LinkedHashSet<>(Arrays.asList(Objects.toString(names, "").split("[|,，]")))) {
            if (InputText.clean(tag).isBlank())
                continue;
            db.update("insert into herb_tag(name) values(?) on duplicate key update name=name", InputText.clean(tag));
            db.update(
                    "insert ignore into herb_knowledge_tag(knowledge_id,tag_id) select ?,id from herb_tag where name=?",
                    id, InputText.clean(tag));
        }
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }

    private static Item normalize(Item v) {
        if (v == null) {
            return null;
        }
        return new Item(trim(v.name()), trim(v.alias()), trim(v.category()), trim(v.nature()), trim(v.meridian()),
                trim(v.effects()), trim(v.notes()), trim(v.contraindication()), trim(v.source()), v.status(),
                trim(v.tags()));
    }

    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Transactional
    @AuditLog(module = "KNOWLEDGE", action = "CREATE")
    @PostMapping("/api/admin/knowledge")
    public R<?> create(@CurrentUser LoginUser user, @RequestBody Item input) {
        Item v = normalize(input);
        validate(v);
        var deleted = db.queryForList("select id from herb_knowledge where name=? and deleted=1 for update", Long.class,
                v.name());
        if (!deleted.isEmpty()) {
            long id = deleted.get(0);
            db.update("update herb_knowledge set deleted=0,create_by=?,create_time=now() where id=?", user.userId(),
                    id);
            return edit(id, v);
        }
        db.update(
                "insert into herb_knowledge(name,alias,category,nature,meridian,effects,notes,contraindication,source,status,create_by) values(?,?,?,?,?,?,?,?,?,?,?)",
                v.name(), Objects.toString(v.alias(), ""), Objects.toString(v.category(), ""),
                Objects.toString(v.nature(), ""), Objects.toString(v.meridian(), ""), v.effects(), v.notes(),
                v.contraindication(), v.source(), !Boolean.FALSE.equals(v.status()), user.userId());
        tags(db.queryForObject("select last_insert_id()", Long.class), v.tags());
        return R.ok();
    }

    private void validate(Item v) {
        if (v == null)
            throw new BizException(ErrorCode.BAD_REQUEST, "请求体不能为空");
        if (tooLong(v.name(), 100) || tooLong(Objects.toString(v.alias(), ""), 255) || tooLong(v.source(), 255)
                || tooLong(Objects.toString(v.category(), ""), 50) || tooLong(Objects.toString(v.nature(), ""), 100)
                || tooLong(Objects.toString(v.meridian(), ""), 100)
                || Arrays.stream(Objects.toString(v.tags(), "").split("[|,，]")).anyMatch(t -> InputText.clean(t).length() > 50)
                || java.util.stream.Stream.of(v.effects(), v.notes(), v.contraindication())
                .anyMatch(t -> t != null && t.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 65535))
            throw new BizException(ErrorCode.BAD_REQUEST, "条目字段或标签过长");
        if (v.name() == null || v.name().isBlank() || v.source() == null || v.source().isBlank())
            throw new BizException(ErrorCode.BAD_REQUEST, "名称和出处必填");
    }

    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Transactional
    @AuditLog(module = "KNOWLEDGE", action = "UPDATE")
    @PutMapping("/api/admin/knowledge/{id}")
    public R<?> edit(@PathVariable long id, @RequestBody Item input) {
        Item v = normalize(input);
        validate(v);
        if (db.update(
                "update herb_knowledge set name=?,alias=?,category=?,nature=?,meridian=?,effects=?,notes=?,contraindication=?,source=?,status=? where id=? and deleted=0",
                v.name(), Objects.toString(v.alias(), ""), Objects.toString(v.category(), ""),
                Objects.toString(v.nature(), ""), Objects.toString(v.meridian(), ""), v.effects(), v.notes(),
                v.contraindication(), v.source(), !Boolean.FALSE.equals(v.status()), id) == 0)
            throw new BizException(ErrorCode.NOT_FOUND);
        tags(id, v.tags());
        return R.ok();
    }

    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @AuditLog(module = "KNOWLEDGE", action = "DELETE")
    @DeleteMapping("/api/admin/knowledge/{id}")
    public R<?> delete(@PathVariable long id) {
        if (db.update("update herb_knowledge set deleted=1 where id=? and deleted=0", id) == 0)
            throw new BizException(ErrorCode.NOT_FOUND);
        return R.ok();
    }
}