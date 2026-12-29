package com.example.delivflowbackend.notification.service;

import com.example.delivflowbackend.common.security.CurrentUserService;
import com.example.delivflowbackend.notification.dto.NotificationPreferencesResponse;
import com.example.delivflowbackend.notification.dto.UpdateNotificationPreferencesRequest;
import com.example.delivflowbackend.notification.entity.NotificationPreferences;
import com.example.delivflowbackend.notification.repository.NotificationPreferencesRepository;
import com.example.delivflowbackend.user.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class NotificationPreferencesService {
    private final CurrentUserService currentUserService;
    private final NotificationPreferencesRepository preferencesRepository;

    @Transactional(readOnly = true)
    public NotificationPreferencesResponse getMyPreferences() {
        User user = currentUserService.getCurrentUser();
        NotificationPreferences preferences = preferencesRepository.findById(user.getId())
                .orElseGet(() -> NotificationPreferences.builder()
                        .userId(user.getId())
                        .build());
        return toResponse(preferences);
    }

    @Transactional
    public NotificationPreferencesResponse updateMyPreferences(UpdateNotificationPreferencesRequest request) {
        User user = currentUserService.getCurrentUser();
        NotificationPreferences preferences = preferencesRepository.findById(user.getId())
                .orElseGet(() -> NotificationPreferences.builder()
                        .userId(user.getId())
                        .build());
        if (request.projectActivity() != null) preferences.setProjectActivity(request.projectActivity());
        if (request.deliverableUpdates() != null) preferences.setDeliverableUpdates(request.deliverableUpdates());
        if (request.clientReviews() != null) preferences.setClientReviews(request.clientReviews());
        if (request.invoiceUpdates() != null) preferences.setInvoiceUpdates(request.invoiceUpdates());
        if (request.workspaceActivity() != null) preferences.setWorkspaceActivity(request.workspaceActivity());
        preferencesRepository.save(preferences);
        return toResponse(preferences);
    }

    private NotificationPreferencesResponse toResponse(NotificationPreferences preferences) {
        return new NotificationPreferencesResponse(
                preferences.isProjectActivity(),
                preferences.isDeliverableUpdates(),
                preferences.isClientReviews(),
                preferences.isInvoiceUpdates(),
                preferences.isWorkspaceActivity());
    }
}
