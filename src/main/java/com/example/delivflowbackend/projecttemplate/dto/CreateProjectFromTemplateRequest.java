package com.example.delivflowbackend.projecttemplate.dto;

import jakarta.validation.constraints.Size;

public record CreateProjectFromTemplateRequest(
        @Size(max = 200) String name,
        @Size(max = 20000) String description
) {
}
