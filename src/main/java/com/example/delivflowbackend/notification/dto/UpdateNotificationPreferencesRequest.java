package com.example.delivflowbackend.notification.dto;

public record UpdateNotificationPreferencesRequest(
        Boolean projectActivity,
        Boolean deliverableUpdates,
        Boolean clientReviews,
        Boolean invoiceUpdates,
        Boolean workspaceActivity
) {}
