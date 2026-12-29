package com.example.delivflowbackend.notification.controller;

import com.example.delivflowbackend.notification.dto.NotificationPreferencesResponse;
import com.example.delivflowbackend.notification.dto.UpdateNotificationPreferencesRequest;
import com.example.delivflowbackend.notification.service.NotificationPreferencesService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/notification-preferences")
@SecurityRequirement(name = "bearerAuth")
@RequiredArgsConstructor
public class NotificationPreferencesController {
    private final NotificationPreferencesService preferencesService;

    @GetMapping
    public NotificationPreferencesResponse getMyPreferences() {
        return preferencesService.getMyPreferences();
    }

    @PatchMapping
    public NotificationPreferencesResponse updateMyPreferences(
            @Valid @RequestBody UpdateNotificationPreferencesRequest request) {
        return preferencesService.updateMyPreferences(request);
    }
}
