package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.announcement;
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
public class AnnouncementController {
    private final JdbcTemplate db;
    public record Item(String title, String content, Boolean pinned, LocalDateTime startTime, LocalDateTime endTime, boolean status) {}

    private static final String SELECT = "select id,title as title,content as content,pinned as pinned,start_time as startTime,end_time as endTime,status as status from announcement h where deleted=0";
    private static final String PUBLIC = " and status=1 and (start_time is null or start_time<=now()) and (end_time is null or end_time>now())";
    private static final String ORDER = " order by pinned desc,id desc";

    @GetMapping("/api/announcements")
    public R<?> visible() { return R.ok(db.queryForList(SELECT+PUBLIC+ORDER)); }

    @GetMapping("/api/admin/announcements")
    public R<?> all() { return R.ok(db.queryForList(SELECT+ORDER)); }



    @Transactional
    @PostMapping("/api/admin/announcements")
    public R<?> create(@CurrentUser LoginUser user,@RequestBody Item v) {
        validate(v);
        db.update("insert into announcement(title,content,pinned,start_time,end_time,status,create_by) values(?,?,?,?,?,?,?)",
            v.title(),v.content(),Boolean.TRUE.equals(v.pinned()),v.startTime(),v.endTime(),v.status(),user.userId());

        return R.ok();
    }

    private void validate(Item v) {
        if (v.title()==null || v.title().isBlank() || v.content()==null || v.content().isBlank() || (v.startTime()!=null && v.endTime()!=null && !v.endTime().isAfter(v.startTime())))
            throw new BizException(ErrorCode.BAD_REQUEST,"请填写标题、正文并检查生效时间");
    }

    @Transactional
    @PutMapping("/api/admin/announcements/{id}")
    public R<?> edit(@PathVariable long id,@RequestBody Item v) {
        validate(v);
        if (db.update("update announcement set title=?,content=?,pinned=?,start_time=?,end_time=?,status=? where id=? and deleted=0",
            v.title(),v.content(),Boolean.TRUE.equals(v.pinned()),v.startTime(),v.endTime(),v.status(),id)==0) throw new BizException(ErrorCode.NOT_FOUND);

        return R.ok();
    }

    @DeleteMapping("/api/admin/announcements/{id}")
    public R<?> delete(@PathVariable long id) {
        if (db.update("update announcement set deleted=1 where id=? and deleted=0",id)==0)
            throw new BizException(ErrorCode.NOT_FOUND);
        return R.ok();
    }
}
