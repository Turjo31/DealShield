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
        jdbcTemplate.update(
                "UPDATE payment_requests SET commission_mode = 'DEDUCT_FROM_PAYOUT' "
                        + "WHERE commission_mode IS NULL");
        jdbcTemplate.update(
                "UPDATE transactions SET commission_amount = 0.00 "
                        + "WHERE commission_amount IS NULL");
        jdbcTemplate.update(
                "UPDATE transactions SET customer_charge_amount = amount "
                        + "WHERE customer_charge_amount IS NULL");
        jdbcTemplate.update(
                "UPDATE transactions SET owner_payout_amount = amount "
                        + "WHERE owner_payout_amount IS NULL");
        jdbcTemplate.update(
                "UPDATE transactions SET commission_mode = 'DEDUCT_FROM_PAYOUT' "
                        + "WHERE commission_mode IS NULL");
        jdbcTemplate.execute(
                "ALTER TABLE payment_requests ALTER COLUMN commission_mode SET NOT NULL");
        jdbcTemplate.execute(
                "ALTER TABLE transactions ALTER COLUMN commission_amount SET NOT NULL");
        jdbcTemplate.execute(
                "ALTER TABLE transactions ALTER COLUMN customer_charge_amount SET NOT NULL");
        jdbcTemplate.execute(
                "ALTER TABLE transactions ALTER COLUMN owner_payout_amount SET NOT NULL");
        jdbcTemplate.execute(
                "ALTER TABLE transactions ALTER COLUMN commission_mode SET NOT NULL");
    }
}
