package edu.hebust.aldxxgcxy.scsx.group5.chatbot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.service.AdminUserService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class AdminUserConcurrencyIntegrationTest {

    private static final long OPERATOR_ID = 2L;

    @Autowired
    private AdminUserService adminUserService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Map<String, Object> originalAdmin;
    private Long createdAdminId;
    private List<Long> temporarilyDisabledAdminIds = List.of();

    @BeforeEach
    void snapshotSeedAdmin() {
        originalAdmin = jdbcTemplate.queryForMap(
                "SELECT role, status, pwd_version, deleted FROM sys_user WHERE id = 1");
    }

    @AfterEach
    void restoreSeedAdminAndCleanup() {
        if (originalAdmin != null) {
            jdbcTemplate.update(
                    "UPDATE sys_user SET role = ?, status = ?, pwd_version = ?, deleted = ? WHERE id = 1",
                    originalAdmin.get("role"), originalAdmin.get("status"),
                    originalAdmin.get("pwd_version"), originalAdmin.get("deleted"));
        }
        if (createdAdminId != null) {
            jdbcTemplate.update("DELETE FROM sys_user WHERE id = ?", createdAdminId);
        }
        if (!temporarilyDisabledAdminIds.isEmpty()) {
            String placeholders = String.join(",", java.util.Collections.nCopies(
                    temporarilyDisabledAdminIds.size(), "?"));
            jdbcTemplate.update(
                    "UPDATE sys_user SET status = 1 WHERE id IN (" + placeholders + ")",
                    temporarilyDisabledAdminIds.toArray());
        }
    }

    @Test
    void concurrentAdminDemotionKeepsAtLeastOneActiveAdmin() throws Exception {
        ensureOnlySeedAdminIsActive();
        createdAdminId = createAdmin("race_demote_" + System.nanoTime());

        ConcurrentOutcome outcome = runConcurrently(
                () -> adminUserService.updateRole(1L, "user", OPERATOR_ID),
                () -> adminUserService.updateRole(createdAdminId, "user", OPERATOR_ID));

        assertEquals(1, outcome.successes(), "exactly one concurrent demotion should succeed");
        assertEquals(1, outcome.stateConflicts(), "the other demotion should be rejected as a state conflict");
        assertEquals(1L, countActiveAdmins(), "one active admin must remain");
    }

    @Test
    void concurrentAdminDisableKeepsAtLeastOneActiveAdmin() throws Exception {
        ensureOnlySeedAdminIsActive();
        createdAdminId = createAdmin("race_disable_" + System.nanoTime());

        ConcurrentOutcome outcome = runConcurrently(
                () -> adminUserService.updateStatus(1L, 0, OPERATOR_ID),
                () -> adminUserService.updateStatus(createdAdminId, 0, OPERATOR_ID));

        assertEquals(1, outcome.successes(), "exactly one concurrent disable should succeed");
        assertEquals(1, outcome.stateConflicts(), "the other disable should be rejected as a state conflict");
        assertEquals(1L, countActiveAdmins(), "one active admin must remain");
    }

    private void ensureOnlySeedAdminIsActive() {
        jdbcTemplate.update(
                "UPDATE sys_user SET role = 'admin', status = 1, deleted = 0 WHERE id = 1");
        temporarilyDisabledAdminIds = jdbcTemplate.queryForList(
                "SELECT id FROM sys_user WHERE role = 'admin' AND status = 1 AND deleted = 0 AND id <> 1",
                Long.class);
        if (!temporarilyDisabledAdminIds.isEmpty()) {
            String placeholders = String.join(",", java.util.Collections.nCopies(
                    temporarilyDisabledAdminIds.size(), "?"));
            jdbcTemplate.update(
                    "UPDATE sys_user SET status = 0 WHERE id IN (" + placeholders + ")",
                    temporarilyDisabledAdminIds.toArray());
        }
    }

    private long createAdmin(String username) {
        jdbcTemplate.update("""
                INSERT INTO sys_user(username, password, nickname, role, status, pwd_version, deleted)
                VALUES(?, 'x', '并发测试管理员', 'admin', 1, 0, 0)
                """, username);
        Long id = jdbcTemplate.queryForObject(
                "SELECT id FROM sys_user WHERE username = ? AND deleted = 0", Long.class, username);
        assertNotNull(id);
        return id;
    }

    private long countActiveAdmins() {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_user WHERE role = 'admin' AND status = 1 AND deleted = 0",
                Long.class);
        return count == null ? 0 : count;
    }

    private static ConcurrentOutcome runConcurrently(ThrowingRunnable first, ThrowingRunnable second)
            throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CyclicBarrier barrier = new CyclicBarrier(2);
        List<Future<Boolean>> futures = new ArrayList<>();
        futures.add(pool.submit(task(barrier, first)));
        futures.add(pool.submit(task(barrier, second)));
        int successes = 0;
        int conflicts = 0;
        try {
            for (Future<Boolean> future : futures) {
                try {
                    if (future.get(15, TimeUnit.SECONDS)) {
                        successes++;
                    } else {
                        conflicts++;
                    }
                } catch (java.util.concurrent.ExecutionException e) {
                    Throwable cause = e.getCause();
                    if (cause instanceof BizException biz && biz.getErrorCode() == ErrorCode.STATE_ERROR) {
                        conflicts++;
                    } else {
                        throw new AssertionError("unexpected concurrent failure", cause);
                    }
                }
            }
        } finally {
            pool.shutdownNow();
        }
        return new ConcurrentOutcome(successes, conflicts);
    }

    private static Callable<Boolean> task(CyclicBarrier barrier, ThrowingRunnable action) {
        return () -> {
            barrier.await(5, TimeUnit.SECONDS);
            try {
                action.run();
                return true;
            } catch (BizException e) {
                if (e.getErrorCode() == ErrorCode.STATE_ERROR) {
                    return false;
                }
                throw e;
            }
        };
    }

    private record ConcurrentOutcome(int successes, int stateConflicts) {
    }

    @FunctionalInterface
    private interface ThrowingRunnable {
        void run() throws Exception;
    }
}
