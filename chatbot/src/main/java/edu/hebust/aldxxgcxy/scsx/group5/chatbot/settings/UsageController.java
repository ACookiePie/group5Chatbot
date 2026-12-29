package edu.hebust.aldxxgcxy.scsx.group5.chatbot.settings;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.*;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.*;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.*;
import java.util.*;
import org.springframework.web.bind.annotation.*;
import lombok.RequiredArgsConstructor;
import java.time.LocalDate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/usage")
public class UsageController {
    private final NamedParameterJdbcTemplate db;
    public record Filter(LocalDate start, LocalDate end, String model, String status, String type, Integer page) {}

    @GetMapping({"/summary","/logs"})
    public R<?> query(@CurrentUser LoginUser user, @ModelAttribute Filter f, jakarta.servlet.http.HttpServletRequest request) {
        if (f.start()!=null && f.end()!=null && f.start().isAfter(f.end()))
            throw new BizException(ErrorCode.BAD_REQUEST,"开始日期不能晚于结束日期");
        int page = f.page()==null ? 1 : Math.max(1,f.page());
        Map<String,Object> args = new HashMap<>();
        args.put("uid",user.userId());
        args.put("offset",(page-1L)*20);
        String where = " from usage_log where user_id=:uid and request_type in ('chat','tool')";
        if (f.start()!=null) { where+=" and create_time>=:start"; args.put("start",f.start()); }
        if (f.end()!=null) { where+=" and create_time<:end"; args.put("end",f.end().plusDays(1)); }
        if (f.model()!=null && !f.model().isBlank()) { where+=" and model=:model"; args.put("model",f.model()); }
        if (f.status()!=null && !f.status().isBlank()) { where+=" and status=:status"; args.put("status",f.status()); }
        if (f.type()!=null && !f.type().isBlank()) { where+=" and request_type=:type"; args.put("type",f.type()); }
        if (request.getRequestURI().endsWith("/summary")) {
            var result = new LinkedHashMap<>(db.queryForMap("""
                select count(case when status='success' then 1 end) successes,
                count(case when status='error' then 1 end) errors,
                count(case when status='aborted' then 1 end) aborted,
                count(*) calls,count(distinct session_id) sessions,count(distinct message_id) messages,
                coalesce(sum(prompt_tokens),0) prompt,coalesce(sum(completion_tokens),0) completion,
                coalesce(sum(total_tokens),0) tokens
                """+where,args));
            result.put("daily",db.queryForList("""
                select date_format(create_time,'%Y-%m-%d') as dayKey, sum(prompt_tokens) prompt,
                       sum(completion_tokens) completion, sum(total_tokens) tokens, count(*) calls
                """+where+" group by dayKey order by dayKey",args));
            result.put("byModel",db.queryForList("select model,sum(total_tokens) tokens,count(*) calls"
                +where+" group by model order by tokens desc,model",args));
            result.put("modelNames",db.queryForList("""
                select distinct model from usage_log where user_id=:uid
                and request_type in ('chat','tool') and model<>'' order by model
                """,args,String.class));
            return R.ok(result);
        }
        var rows = db.queryForList("select id,date_format(create_time,'%Y-%m-%dT%H:%i:%s') as createTime,model,request_type as requestType,prompt_tokens as promptTokens,completion_tokens as completionTokens,total_tokens as totalTokens,latency_ms as latencyMs,status"
            +where+" order by create_time desc,id desc limit 20 offset :offset",args);
        return R.ok(PageResult.of(rows,db.queryForObject("select count(*)"+where,args,Long.class),page,20));
    }
}
