package edu.hebust.aldxxgcxy.scsx.group5.chatbot;

import java.sql.Connection;
import javax.sql.DataSource;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * 拦截误把 test/e2e profile 指向共享/生产库（如 herb_store）的配置。
 * 测试启动时会重建表，数据库名必须以 _test 结尾。
 */
@Configuration
@Profile({"test", "e2e"})
public class TestDatabaseGuard {

    public TestDatabaseGuard(DataSource dataSource) throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            String database = connection.getCatalog();
            if (database == null || !database.endsWith("_test")) {
                throw new IllegalStateException("Refusing to run tests against database '" + database
                        + "': test/e2e profiles rebuild tables. Set TEST_DB_URL to an isolated *_test database"
                        + " (e.g. herb_store_test).");
            }
        }
    }
}
