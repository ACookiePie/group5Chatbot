package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.announcement;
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
import java.time.LocalDateTime;

@RestController
@RequiredArgsConstructor
public class AnnouncementController {
    private final JdbcTemplate db;
    public record Item(String title, String content, Boolean pinned, LocalDateTime startTime, LocalDateTime endTime, Boolean status) {
        public Item {
            title = InputText.clean(title);
            content = InputText.clean(content);
        }
    }

    private static final String SELECT = "select id,title as title,content as content,pinned as pinned,date_format(start_time,'%Y-%m-%dT%H:%i:%s') as startTime,date_format(end_time,'%Y-%m-%dT%H:%i:%s') as endTime,status as status from announcement h where deleted=0";
    private static final String PUBLIC = " and status=1 and (start_time is null or start_time<=now()) and (end_time is null or end_time>now())";
    private static final String ORDER = " order by pinned desc,id desc";

    @GetMapping("/api/announcements")
    public R<?> visible() { return R.ok(db.queryForList(SELECT+PUBLIC+ORDER)); }

    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @GetMapping("/api/admin/announcements")
    public R<?> all() { return R.ok(db.queryForList(SELECT+ORDER)); }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }

    private static Item normalize(Item v) {
        if (v == null) {
            return null;
        }
        return new Item(trim(v.title()), trim(v.content()), v.pinned(), v.startTime(), v.endTime(), v.status());
    }

    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Transactional
    @AuditLog(module="ANNOUNCEMENT", action="CREATE")
    @PostMapping("/api/admin/announcements")
    public R<?> create(@CurrentUser LoginUser user,@RequestBody Item input) {
        Item v = normalize(input);
        validate(v);
        db.update("insert into announcement(title,content,pinned,start_time,end_time,status,create_by) values(?,?,?,?,?,?,?)",
            v.title(),v.content(),Boolean.TRUE.equals(v.pinned()),v.startTime(),v.endTime(),!Boolean.FALSE.equals(v.status()),user.userId());

        return R.ok();
    }

    private void validate(Item v) {
        if (v == null || v.title()==null || v.title().length()>100 || (v.content()!=null && v.content().getBytes(java.nio.charset.StandardCharsets.UTF_8).length>65535) || v.title().isBlank() || v.content()==null || v.content().isBlank() || (v.startTime()!=null && v.endTime()!=null && !v.endTime().isAfter(v.startTime())))
            throw new BizException(ErrorCode.BAD_REQUEST,"请填写标题、正文并检查生效时间");
    }

    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Transactional
    @AuditLog(module="ANNOUNCEMENT", action="UPDATE")
    @PutMapping("/api/admin/announcements/{id}")
    public R<?> edit(@PathVariable long id,@RequestBody Item input) {
        Item v = normalize(input);
        validate(v);
        if (db.update("update announcement set title=?,content=?,pinned=?,start_time=?,end_time=?,status=? where id=? and deleted=0",
            v.title(),v.content(),Boolean.TRUE.equals(v.pinned()),v.startTime(),v.endTime(),!Boolean.FALSE.equals(v.status()),id)==0) throw new BizException(ErrorCode.NOT_FOUND);

        return R.ok();
    }

    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @AuditLog(module="ANNOUNCEMENT", action="DELETE")
    @DeleteMapping("/api/admin/announcements/{id}")
    public R<?> delete(@PathVariable long id) {
        if (db.update("update announcement set deleted=1 where id=? and deleted=0",id)==0)
            throw new BizException(ErrorCode.NOT_FOUND);
        return R.ok();
    }
}
