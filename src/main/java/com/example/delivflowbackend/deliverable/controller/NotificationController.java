package com.example.delivflowbackend.deliverable.controller;

import com.example.delivflowbackend.deliverable.dto.NotificationResponse;
import com.example.delivflowbackend.deliverable.service.DeliverableService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/notifications")
@SecurityRequirement(name = "bearerAuth")
@RequiredArgsConstructor
public class NotificationController {
    private final DeliverableService deliverableService;

    @GetMapping
    public List<NotificationResponse> listNotifications(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return deliverableService.listNotifications(
                page == null ? 0 : page, size == null ? 50 : size);
    }

    @GetMapping("/summary")
    public Map<String, Long> summary() {
        return Map.of("unreadCount", deliverableService.notificationSummary().unreadCount());
    }

    @PatchMapping("/{notificationId}/read")
    public NotificationResponse markRead(@PathVariable UUID notificationId) {
        return deliverableService.markNotificationRead(notificationId);
    }

    @PostMapping("/read-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markAllRead() {
        deliverableService.markAllNotificationsRead();
    }
}
