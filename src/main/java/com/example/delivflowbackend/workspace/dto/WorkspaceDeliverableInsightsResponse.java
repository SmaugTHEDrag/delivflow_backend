package com.example.delivflowbackend.workspace.dto;

public record WorkspaceDeliverableInsightsResponse(
        long totalDeliverables,
        long draftDeliverables,
        long inReviewDeliverables,
        long changesRequestedDeliverables,
        long approvedDeliverables,
        long archivedDeliverables,
        long pendingClientReviews
) {
}
