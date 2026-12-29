package edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.service;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.dto.AdminStatsOverview;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.dto.AdminTrendPoint;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AdminStatsService {

    private final JdbcTemplate jdbcTemplate;

    public AdminStatsOverview overview() {
        long userCount = count("SELECT COUNT(*) FROM sys_user WHERE deleted = 0");
        long sessionCount = count("SELECT COUNT(*) FROM chat_session WHERE deleted = 0");
        long messageCount = count("SELECT COUNT(*) FROM chat_message");
        long totalTokens = count("SELECT COALESCE(SUM(total_tokens), 0) FROM usage_log WHERE request_type IN ('chat','tool')");
        long memberCount = count("SELECT COUNT(*) FROM member WHERE deleted = 0");
        long lowInventoryCount = count(
                "SELECT COUNT(*) FROM inventory_item WHERE deleted = 0 AND quantity <= safe_stock");
        return new AdminStatsOverview(userCount, sessionCount, messageCount, totalTokens,
                memberCount, lowInventoryCount);
    }

    public List<AdminTrendPoint> trend(Integer days) {
        int range = days == null ? 7 : days;
        if (range < 1 || range > 30) {
            throw new BizException(ErrorCode.BAD_REQUEST, "统计天数需在 1-30 之间");
        }
        LocalDate today = LocalDate.now();
        LocalDate startDate = today.minusDays(range - 1L);
        LocalDateTime start = startDate.atStartOfDay();
        LocalDateTime end = today.plusDays(1).atStartOfDay();

        String sql = "SELECT CAST(create_time AS DATE) AS stat_date, COUNT(*) AS request_count, "
                + "COALESCE(SUM(prompt_tokens), 0) AS prompt_tokens, "
                + "COALESCE(SUM(completion_tokens), 0) AS completion_tokens, "
                + "COALESCE(SUM(total_tokens), 0) AS total_tokens "
                + "FROM usage_log WHERE request_type IN ('chat','tool') AND create_time >= ? AND create_time < ? "
                + "GROUP BY CAST(create_time AS DATE) ORDER BY stat_date";
        Map<LocalDate, AdminTrendPoint> byDate = new HashMap<>();
        jdbcTemplate.query(sql, rs -> {
            Date date = rs.getDate("stat_date");
            if (date != null) {
                LocalDate day = date.toLocalDate();
                byDate.put(day, new AdminTrendPoint(
                        day.toString(),
                        rs.getLong("request_count"),
                        rs.getLong("prompt_tokens"),
                        rs.getLong("completion_tokens"),
                        rs.getLong("total_tokens")));
            }
        }, start, end);

        List<AdminTrendPoint> points = new ArrayList<>(range);
        for (int i = 0; i < range; i++) {
            LocalDate day = startDate.plusDays(i);
            points.add(byDate.getOrDefault(day, new AdminTrendPoint(day.toString(), 0, 0, 0, 0)));
        }
        return points;
    }

    private long count(String sql) {
        Long value = jdbcTemplate.queryForObject(sql, Long.class);
        return value == null ? 0 : value;
    }
}
