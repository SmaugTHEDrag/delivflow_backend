package com.example.delivflowbackend.notification;

import com.example.delivflowbackend.common.security.CurrentUserService;
import com.example.delivflowbackend.notification.repository.NotificationPreferencesRepository;
import com.example.delivflowbackend.user.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import org.springframework.security.oauth2.jwt.Jwt;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.password=dummy",
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=none"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class NotificationPreferencesEndpointTest {
    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private NotificationPreferencesRepository repository;

    @MockitoBean private JwtDecoder jwtDecoder;
    @MockitoBean private CurrentUserService currentUserService;

    private final UUID userId = UUID.randomUUID();

    @BeforeEach
    void setup() {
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
        repository.deleteAll();

        User user = new User();
        user.setId(userId);
        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(currentUserService.requireLocalUser(org.mockito.ArgumentMatchers.any(Jwt.class))).thenReturn(user);
    }

    @Test
    void patchAndGetPersistAllFiveAuthenticatedUserPreferences() throws Exception {
        mockMvc.perform(patch("/api/notification-preferences")
                        .with(jwt().jwt(token -> token.subject("test-subject")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "projectActivity": true,
                                  "deliverableUpdates": true,
                                  "clientReviews": true,
                                  "invoiceUpdates": true,
                                  "workspaceActivity": true
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectActivity").value(true))
                .andExpect(jsonPath("$.deliverableUpdates").value(true))
                .andExpect(jsonPath("$.clientReviews").value(true))
                .andExpect(jsonPath("$.invoiceUpdates").value(true))
                .andExpect(jsonPath("$.workspaceActivity").value(true));

        mockMvc.perform(get("/api/notification-preferences")
                        .with(jwt().jwt(token -> token.subject("test-subject"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectActivity").value(true))
                .andExpect(jsonPath("$.deliverableUpdates").value(true))
                .andExpect(jsonPath("$.clientReviews").value(true))
                .andExpect(jsonPath("$.invoiceUpdates").value(true))
                .andExpect(jsonPath("$.workspaceActivity").value(true));

        var persisted = repository.findById(userId).orElseThrow();
        org.assertj.core.api.Assertions.assertThat(persisted.isProjectActivity()).isTrue();
        org.assertj.core.api.Assertions.assertThat(persisted.isDeliverableUpdates()).isTrue();
        org.assertj.core.api.Assertions.assertThat(persisted.isClientReviews()).isTrue();
        org.assertj.core.api.Assertions.assertThat(persisted.isInvoiceUpdates()).isTrue();
        org.assertj.core.api.Assertions.assertThat(persisted.isWorkspaceActivity()).isTrue();
    }
}
