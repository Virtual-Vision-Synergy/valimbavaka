package org.vvs.valimbavaka.feature.day.controller;

import org.springframework.jdbc.core.JdbcTemplate;

/** One day per date on the shared test database: a test that opens today first forgets the day of the others. */
final class BusinessDayTestData {

    private BusinessDayTestData() {}

    static void forgetTheDays(JdbcTemplate jdbcTemplate) {
        jdbcTemplate.update(
                "update delivery_orders set status = 'CANCELLED', sale_id = null where sale_id is not null");
        jdbcTemplate.update("delete from sale_payments");
        jdbcTemplate.update("delete from sale_lines");
        jdbcTemplate.update("delete from sales");
        jdbcTemplate.update("delete from business_day_transfers");
        jdbcTemplate.update("delete from business_days");
    }
}
