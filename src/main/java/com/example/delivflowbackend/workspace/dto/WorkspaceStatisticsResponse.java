package com.example.delivflowbackend.workspace.dto;

public record WorkspaceStatisticsResponse(
        long totalProjects,
        long activeProjects,
        long completedProjects,
        long onHoldProjects,
        long archivedProjects
) {
}
