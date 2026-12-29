package com.example.delivflowbackend.deliverable.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateDeliverableRequest(
        @NotBlank @Size(max = 200) String title,
        @Size(max = 20000) String description,
        @Size(max = 4096) String resourceUrl
) {}
