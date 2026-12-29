package edu.hebust.aldxxgcxy.scsx.group5.chatbot.knowledge;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.*;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.*;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.*;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;

@RestController
@RequiredArgsConstructor
public class HerbController {
    private final JdbcTemplate db;
    public record Item(String name, String alias, String category, String nature, String meridian, String effects, String notes, String contraindication, String source, boolean status, String tags) {}

    private static final String SELECT = "select id,name as name,alias as alias,category as category,nature as nature,meridian as meridian,effects as effects,notes as notes,contraindication as contraindication,source as source,status as status,(select group_concat(t.name separator '|') from herb_tag t join herb_knowledge_tag r on t.id=r.tag_id where r.knowledge_id=h.id) tags from herb_knowledge h where deleted=0";
    private static final String PUBLIC = " and status=1";
    private static final String ORDER = " order by id desc";

    @GetMapping("/api/knowledge")
    public R<?> visible() { return R.ok(db.queryForList(SELECT+PUBLIC+ORDER)); }

    @GetMapping("/api/admin/knowledge")
    public R<?> all() { return R.ok(db.queryForList(SELECT+ORDER)); }

    @GetMapping("/api/knowledge/{id}")
    public R<?> detail(@PathVariable long id) {
        return R.ok(db.queryForList(SELECT+PUBLIC+" and id=?",id).stream().findFirst()
            .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND)));
    }

    private void tags(long id,String names) {
        db.update("delete from herb_knowledge_tag where knowledge_id=?",id);
        for (String tag : new LinkedHashSet<>(Arrays.asList(Objects.toString(names,"").split("[|,，]")))) {
            if (tag.isBlank()) continue;
            db.update("insert into herb_tag(name) values(?) on duplicate key update name=name",tag.trim());
            db.update("insert ignore into herb_knowledge_tag(knowledge_id,tag_id) select ?,id from herb_tag where name=?",id,tag.trim());
        }
    }

    @Transactional
    @PostMapping("/api/admin/knowledge")
    public R<?> create(@CurrentUser LoginUser user,@RequestBody Item v) {
        validate(v);
        db.update("insert into herb_knowledge(name,alias,category,nature,meridian,effects,notes,contraindication,source,status,create_by) values(?,?,?,?,?,?,?,?,?,?,?)",
            v.name(),v.alias(),v.category(),v.nature(),v.meridian(),v.effects(),v.notes(),v.contraindication(),v.source(),v.status(),user.userId());
        tags(db.queryForObject("select last_insert_id()",Long.class),v.tags());
        return R.ok();
    }

    private void validate(Item v) {
        if (v.name()==null || v.name().isBlank() || v.source()==null || v.source().isBlank())
            throw new BizException(ErrorCode.BAD_REQUEST,"名称和出处必填");
    }

    @Transactional
    @PutMapping("/api/admin/knowledge/{id}")
    public R<?> edit(@PathVariable long id,@RequestBody Item v) {
        validate(v);
        if (db.update("update herb_knowledge set name=?,alias=?,category=?,nature=?,meridian=?,effects=?,notes=?,contraindication=?,source=?,status=? where id=? and deleted=0",
            v.name(),v.alias(),v.category(),v.nature(),v.meridian(),v.effects(),v.notes(),v.contraindication(),v.source(),v.status(),id)==0) throw new BizException(ErrorCode.NOT_FOUND);
        tags(id,v.tags());
        return R.ok();
    }

    @DeleteMapping("/api/admin/knowledge/{id}")
    public R<?> delete(@PathVariable long id) {
        if (db.update("update herb_knowledge set deleted=1 where id=? and deleted=0",id)==0)
            throw new BizException(ErrorCode.NOT_FOUND);
        return R.ok();
    }
}