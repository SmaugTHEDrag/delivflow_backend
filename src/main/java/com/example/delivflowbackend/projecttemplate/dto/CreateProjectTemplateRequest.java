package com.example.delivflowbackend.projecttemplate.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateProjectTemplateRequest(
        @NotBlank @Size(max = 200) String name,
        @Size(max = 20000) String description,
        @NotBlank @Size(max = 200) String defaultProjectName,
        @Size(max = 20000) String defaultProjectDescription
) {
}
