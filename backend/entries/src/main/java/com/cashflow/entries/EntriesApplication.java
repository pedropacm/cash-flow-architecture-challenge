package com.cashflow.entries;

import java.time.Clock;
import javax.sql.DataSource;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.SQLErrorCodeSQLExceptionTranslator;

@SpringBootApplication
public class EntriesApplication {
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    JdbcClient jdbcClient(DataSource dataSource) {
        var template = new JdbcTemplate(dataSource);
        template.setExceptionTranslator(new SQLErrorCodeSQLExceptionTranslator(dataSource));
        return JdbcClient.create(template);
    }

    public static void main(String[] args) {
        SpringApplication.run(EntriesApplication.class, args);
    }
}
