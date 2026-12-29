package edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.aspect;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.crypto.MaskUtil;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.LoginUser;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.UserContext;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.JsonUtil;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.validation.BindingResult;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.multipart.MultipartFile;

@Slf4j
@Aspect
@Component
@Order(10)
@RequiredArgsConstructor
public class AuditAspect {

    private final AuditLogRecordMapper auditLogRecordMapper;

    @Around("@annotation(auditLog)")
    public Object around(ProceedingJoinPoint pjp, AuditLog auditLog) throws Throwable {
        long start = System.currentTimeMillis();
        boolean success = true;
        String errorMsg = null;
        try {
            return pjp.proceed();
        } catch (Throwable t) {
            success = false;
            errorMsg = t.getMessage();
            throw t;
        } finally {
            save(pjp, auditLog, success, errorMsg, System.currentTimeMillis() - start);
        }
    }

    private void save(ProceedingJoinPoint pjp, AuditLog auditLog, boolean success, String errorMsg, long duration) {
        try {
            AuditLogRecord record = new AuditLogRecord();
            LoginUser user = UserContext.get();
            if (user != null) {
                record.setUserId(user.userId());
                record.setUsername(user.username());
            }
            record.setModule(auditLog.module());
            record.setAction(auditLog.action());
            record.setMethod(((MethodSignature) pjp.getSignature()).getMethod().getName());
            record.setParamsMasked(MaskUtil.maskJson(JsonUtil.toJson(safeArgs(pjp.getArgs()))));
            record.setSuccess(success ? 1 : 0);
            record.setErrorMsg(errorMsg);
            record.setDurationMs(duration);
            record.setCreateTime(LocalDateTime.now());
            ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs != null) {
                HttpServletRequest request = attrs.getRequest();
                record.setPath(request.getRequestURI());
                String forwarded = request.getHeader("X-Forwarded-For");
                record.setIp(forwarded == null || forwarded.isBlank()
                        ? request.getRemoteAddr() : forwarded.split(",")[0].trim());
            }
            auditLogRecordMapper.insert(record);
        } catch (Exception e) {
            log.warn("audit log save failed: {}", e.getMessage());
        }
    }

    private List<Object> safeArgs(Object[] args) {
        List<Object> list = new ArrayList<>();
        if (args == null) {
            return list;
        }
        Arrays.stream(args).forEach(arg -> {
            if (arg == null || arg instanceof ServletRequest || arg instanceof ServletResponse
                    || arg instanceof MultipartFile || arg instanceof BindingResult) {
                return;
            }
            list.add(arg);
        });
        return list;
    }
}