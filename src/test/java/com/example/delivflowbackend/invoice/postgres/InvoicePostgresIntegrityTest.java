package com.example.delivflowbackend.invoice.postgres;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "spring.flyway.enabled=true",
        "spring.jpa.hibernate.ddl-auto=validate"
})
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "DELIVFLOW_TEST_POSTGRES_URL", matches = "jdbc:postgresql:.*")
class InvoicePostgresIntegrityTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @DynamicPropertySource
    static void configurePostgres(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("DELIVFLOW_TEST_POSTGRES_URL"));
        registry.add("spring.datasource.username", () -> System.getenv("DELIVFLOW_TEST_POSTGRES_USERNAME"));
        registry.add("spring.datasource.password", () -> System.getenv("DELIVFLOW_TEST_POSTGRES_PASSWORD"));
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        registry.add("spring.jpa.database-platform", () -> "org.hibernate.dialect.PostgreSQLDialect");
    }

    @Test
    void flywayVersionAndInvoiceIntegrityConstraintsExist() {
        Integer flywayVersion = jdbcTemplate.queryForObject(
                "select max(version::int) from flyway_schema_history where success",
                Integer.class);
        Integer currencyConstraints = jdbcTemplate.queryForObject(
                "select count(*) from pg_constraint where conname = 'ck_invoices_currency_code'",
                Integer.class);
        Integer paymentConstraints = jdbcTemplate.queryForObject(
                "select count(*) from pg_constraint where conname in "
                        + "('ck_invoice_payments_amount_positive', 'ck_invoice_payments_reversal')",
                Integer.class);
        String currencyDefault = jdbcTemplate.queryForObject(
                "select column_default from information_schema.columns "
                        + "where table_name = 'invoices' and column_name = 'currency_code'",
                String.class);

        String unitPriceConstraintDef = jdbcTemplate.queryForObject(
                "select pg_get_constraintdef(oid) from pg_constraint "
                        + "where conname = 'ck_invoice_items_unit_price_limit'",
                String.class);

        assertThat(flywayVersion).isGreaterThanOrEqualTo(18);
        assertThat(currencyConstraints).isEqualTo(1);
        assertThat(paymentConstraints).isEqualTo(2);
        assertThat(currencyDefault).contains("VND");
        assertThat(unitPriceConstraintDef).contains("9999999999999.99");
    }
}
