package com.example.delivflowbackend.projecttemplate.controller;

import com.example.delivflowbackend.common.exception.GlobalExceptionHandler;
import com.example.delivflowbackend.projecttemplate.dto.ProjectTemplateResponse;
import com.example.delivflowbackend.projecttemplate.service.ProjectTemplateService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class ProjectTemplateControllerTest {
    @Mock private ProjectTemplateService projectTemplateService;
    private MockMvc mockMvc;
    private UUID workspaceId;

    @BeforeEach
    void setUp() {
        workspaceId = UUID.randomUUID();
        mockMvc = MockMvcBuilders
                .standaloneSetup(new ProjectTemplateController(projectTemplateService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void createReturnsCreatedAndTemplateResponse() throws Exception {
        UUID templateId = UUID.randomUUID();
        UUID creatorId = UUID.randomUUID();
        when(projectTemplateService.createTemplate(eq(workspaceId), any()))
                .thenReturn(new ProjectTemplateResponse(
                        templateId,
                        workspaceId,
                        "Website",
                        "Reusable setup",
                        "Website",
                        "Launch",
                        creatorId,
                        Instant.parse("2026-12-13T00:00:00Z"),
                        Instant.parse("2026-12-13T00:00:00Z")));

        mockMvc.perform(post("/api/workspaces/{workspaceId}/project-templates", workspaceId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Website",
                                  "description": "Reusable setup",
                                  "defaultProjectName": "Website",
                                  "defaultProjectDescription": "Launch"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(templateId.toString()))
                .andExpect(jsonPath("$.workspaceId").value(workspaceId.toString()))
                .andExpect(jsonPath("$.name").value("Website"));
    }

    @Test
    void createRejectsBlankRequiredFields() throws Exception {
        mockMvc.perform(post("/api/workspaces/{workspaceId}/project-templates", workspaceId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": " ",
                                  "description": null,
                                  "defaultProjectName": " ",
                                  "defaultProjectDescription": null
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"));
    }

    @Test
    void patchRejectsEmptyRequest() throws Exception {
        UUID templateId = UUID.randomUUID();
        when(projectTemplateService.updateTemplate(eq(workspaceId), eq(templateId), any()))
                .thenThrow(new IllegalArgumentException(
                        "At least one template field must be provided"));

        mockMvc.perform(patch(
                        "/api/workspaces/{workspaceId}/project-templates/{templateId}",
                        workspaceId,
                        templateId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("At least one template field must be provided"));
    }
}
