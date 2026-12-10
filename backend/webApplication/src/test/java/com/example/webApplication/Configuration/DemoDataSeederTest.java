package com.example.webApplication.Configuration;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.jdbc.core.JdbcTemplate;

@ExtendWith(MockitoExtension.class)
class DemoDataSeederTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Test
    void skipsWhenDemoProductsAlreadyExist() {
        DemoDataSeeder.SqlScriptRunner runner = mock(DemoDataSeeder.SqlScriptRunner.class);
        when(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM products WHERE slug LIKE 'demo-%'", Long.class))
            .thenReturn(25L);

        DemoDataSeeder seeder = new DemoDataSeeder(jdbcTemplate, runner);
        seeder.run(new DefaultApplicationArguments());

        verify(runner, never()).run(any());
    }

    @Test
    void executesDemoSqlScriptWhenNoDemoProductsExist() {
        DemoDataSeeder.SqlScriptRunner runner = mock(DemoDataSeeder.SqlScriptRunner.class);
        when(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM products WHERE slug LIKE 'demo-%'", Long.class))
            .thenReturn(0L);

        DemoDataSeeder seeder = new DemoDataSeeder(jdbcTemplate, runner);
        seeder.run(new DefaultApplicationArguments());

        verify(runner).run(any());
    }
}
