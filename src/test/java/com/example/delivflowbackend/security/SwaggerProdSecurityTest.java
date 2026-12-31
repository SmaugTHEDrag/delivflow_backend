package com.example.delivflowbackend.security;

import com.example.delivflowbackend.common.security.CurrentUserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(
        properties = {
                "spring.flyway.enabled=false",
                "spring.jpa.hibernate.ddl-auto=none"
        }
)
@AutoConfigureMockMvc
@ActiveProfiles({"test", "prod"})
class SwaggerProdSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private CurrentUserService currentUserService;

    @Test
    void apiDocsAndSwaggerUiAreDeniedAnonymouslyInProductionProfile() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/swagger-ui.html"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void apiDocsAndSwaggerUiAreDeniedEvenForAuthenticatedUsersInProductionProfile() throws Exception {
        mockMvc.perform(get("/v3/api-docs")
                        .with(jwt().jwt(token -> token.subject("authenticated-user"))))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/swagger-ui/index.html")
                        .with(jwt().jwt(token -> token.subject("authenticated-user"))))
                .andExpect(status().isForbidden());
    }
}
