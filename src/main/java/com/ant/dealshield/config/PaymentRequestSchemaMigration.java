package com.ant.dealshield.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class PaymentRequestSchemaMigration implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;

    public PaymentRequestSchemaMigration(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        jdbcTemplate.execute(
                "ALTER TABLE payment_requests ALTER COLUMN customer_id DROP NOT NULL");
    }
}
