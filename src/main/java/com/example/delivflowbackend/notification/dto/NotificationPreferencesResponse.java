package com.example.delivflowbackend.notification.dto;

public record NotificationPreferencesResponse(
        boolean projectActivity,
        boolean deliverableUpdates,
        boolean clientReviews,
        boolean invoiceUpdates,
        boolean workspaceActivity
) {}
