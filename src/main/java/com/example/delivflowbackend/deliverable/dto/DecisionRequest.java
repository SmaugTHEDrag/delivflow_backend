package com.example.delivflowbackend.deliverable.dto;

import com.example.delivflowbackend.deliverable.entity.ApprovalDecision;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record DecisionRequest(
        @NotNull ApprovalDecision decision,
        @Size(max = 10000) String reason
) {}
