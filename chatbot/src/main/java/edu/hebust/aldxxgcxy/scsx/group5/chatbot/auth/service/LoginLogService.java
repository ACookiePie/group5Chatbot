package edu.hebust.aldxxgcxy.scsx.group5.chatbot.auth.service;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.auth.entity.LoginLogEntity;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.auth.mapper.LoginLogMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class LoginLogService {

    private final LoginLogMapper loginLogMapper;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(Long userId, String username, String ip, boolean success, String message) {
        try {
            LoginLogEntity logEntity = new LoginLogEntity();
            logEntity.setUserId(userId);
            logEntity.setUsername(username);
            logEntity.setIp(truncate(ip == null ? "" : ip.replace("\r", "").replace("\n", ""), 64));
            logEntity.setResult(success ? 1 : 0);
            logEntity.setMessage(message == null ? "" : message);
            logEntity.setCreateTime(LocalDateTime.now());
            loginLogMapper.insert(logEntity);
        } catch (Exception e) {
            log.warn("login log save failed: {}", e.getMessage());
        }
    }

    private static String truncate(String value, int maxLength) {
        return value.length() > maxLength ? value.substring(0, maxLength) : value;
    }
}
