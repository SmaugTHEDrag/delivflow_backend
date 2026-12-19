package com.example.delivflowbackend.notification.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

@Entity
@Table(name = "notification_preferences")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificationPreferences {
    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "project_activity", nullable = false)
    @Builder.Default private boolean projectActivity = true;
    @Column(name = "deliverable_updates", nullable = false)
    @Builder.Default private boolean deliverableUpdates = true;
    @Column(name = "client_reviews", nullable = false)
    @Builder.Default private boolean clientReviews = true;
    @Column(name = "invoice_updates", nullable = false)
    @Builder.Default private boolean invoiceUpdates = true;
    @Column(name = "workspace_activity", nullable = false)
    @Builder.Default private boolean workspaceActivity = true;
}
