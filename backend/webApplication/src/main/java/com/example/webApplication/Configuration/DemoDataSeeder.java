package com.example.webApplication.Configuration;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;

import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.EncodedResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Seeds realistic demo catalog, voucher, inventory, and order records once when running
 * under the {@code demo} profile with {@code app.demo.enabled=true}.
 */
@Component
@Order(2)
@Profile("demo")
@ConditionalOnProperty(name = "app.demo.enabled", havingValue = "true")
public class DemoDataSeeder implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    @FunctionalInterface
    interface SqlScriptRunner {
        void run(EncodedResource script);
    }

    private final JdbcTemplate jdbcTemplate;
    private final SqlScriptRunner scriptRunner;

    @Autowired
    public DemoDataSeeder(JdbcTemplate jdbcTemplate, DataSource dataSource) {
        this(jdbcTemplate, script -> {
            Connection connection = DataSourceUtils.getConnection(dataSource);
            try {
                ScriptUtils.executeSqlScript(
                    connection,
                    script,
                    false,
                    false,
                    ScriptUtils.DEFAULT_COMMENT_PREFIX,
                    ScriptUtils.DEFAULT_STATEMENT_SEPARATOR,
                    ScriptUtils.DEFAULT_BLOCK_COMMENT_START_DELIMITER,
                    ScriptUtils.DEFAULT_BLOCK_COMMENT_END_DELIMITER
                );
            } finally {
                DataSourceUtils.releaseConnection(connection, dataSource);
            }
        });
    }

    DemoDataSeeder(JdbcTemplate jdbcTemplate, SqlScriptRunner scriptRunner) {
        this.jdbcTemplate = jdbcTemplate;
        this.scriptRunner = scriptRunner;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        Long existingDemoProducts = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM products WHERE slug LIKE 'demo-%'",
            Long.class
        );
        if (existingDemoProducts != null && existingDemoProducts > 0) {
            log.info("Demo catalog data already present ({} demo products); skipping demo-data.sql", existingDemoProducts);
            return;
        }

        EncodedResource script = new EncodedResource(new ClassPathResource("demo/demo-data.sql"), StandardCharsets.UTF_8);
        scriptRunner.run(script);
        log.info("Seeded realistic demo catalog, voucher, inventory, and order data from classpath:demo/demo-data.sql");
    }
}
