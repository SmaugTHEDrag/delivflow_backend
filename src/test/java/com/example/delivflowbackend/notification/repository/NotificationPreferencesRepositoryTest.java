package com.example.delivflowbackend.notification.repository;

import com.example.delivflowbackend.notification.entity.NotificationPreferences;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "spring.datasource.password=dummy",
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=none"
})
@ActiveProfiles("test")
class NotificationPreferencesRepositoryTest {
    @Autowired
    private NotificationPreferencesRepository repository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @BeforeEach
    void createTable() {
        jdbcTemplate.execute("DROP TABLE IF EXISTS notification_preferences");
        jdbcTemplate.execute("""
                CREATE TABLE notification_preferences (
                    user_id UUID PRIMARY KEY,
                    project_activity BOOLEAN NOT NULL,
                    deliverable_updates BOOLEAN NOT NULL,
                    client_reviews BOOLEAN NOT NULL,
                    invoice_updates BOOLEAN NOT NULL,
                    workspace_activity BOOLEAN NOT NULL
                )
                """);
    }

    @Test
    void persistsAllPreferencesForOneUser() {
        UUID userId = UUID.randomUUID();
        NotificationPreferences preferences = NotificationPreferences.builder()
                .userId(userId)
                .projectActivity(false)
                .deliverableUpdates(true)
                .clientReviews(false)
                .invoiceUpdates(true)
                .workspaceActivity(false)
                .build();

        repository.saveAndFlush(preferences);

        NotificationPreferences persisted = repository.findById(userId).orElseThrow();
        assertThat(persisted.getUserId()).isEqualTo(userId);
        assertThat(persisted.isProjectActivity()).isFalse();
        assertThat(persisted.isDeliverableUpdates()).isTrue();
        assertThat(persisted.isClientReviews()).isFalse();
        assertThat(persisted.isInvoiceUpdates()).isTrue();
        assertThat(persisted.isWorkspaceActivity()).isFalse();
    }
}
