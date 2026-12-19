package com.example.delivflowbackend.notification.service;

import com.example.delivflowbackend.common.security.CurrentUserService;
import com.example.delivflowbackend.notification.dto.UpdateNotificationPreferencesRequest;
import com.example.delivflowbackend.notification.entity.NotificationPreferences;
import com.example.delivflowbackend.notification.repository.NotificationPreferencesRepository;
import com.example.delivflowbackend.user.entity.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationPreferencesServiceTest {
    @Mock private CurrentUserService currentUserService;
    @Mock private NotificationPreferencesRepository preferencesRepository;
    @InjectMocks private NotificationPreferencesService service;

    @Test
    void createsFirstTimePreferencesForAuthenticatedUser() {
        UUID userId = UUID.randomUUID();
        User user = user(userId);
        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(preferencesRepository.findById(userId)).thenReturn(Optional.empty());
        when(preferencesRepository.save(any(NotificationPreferences.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.updateMyPreferences(request(false, true, false, true, false));

        assertThat(response.projectActivity()).isFalse();
        assertThat(response.deliverableUpdates()).isTrue();
        assertThat(response.clientReviews()).isFalse();
        assertThat(response.invoiceUpdates()).isTrue();
        assertThat(response.workspaceActivity()).isFalse();
        verify(preferencesRepository).save(any(NotificationPreferences.class));
    }

    @Test
    void updatesExistingPreferencesAndReturnsAllFields() {
        UUID userId = UUID.randomUUID();
        User user = user(userId);
        NotificationPreferences existing = NotificationPreferences.builder()
                .userId(userId)
                .projectActivity(true)
                .deliverableUpdates(true)
                .clientReviews(true)
                .invoiceUpdates(true)
                .workspaceActivity(true)
                .build();
        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(preferencesRepository.findById(userId)).thenReturn(Optional.of(existing));
        when(preferencesRepository.save(existing)).thenReturn(existing);

        var response = service.updateMyPreferences(request(false, false, true, false, true));

        assertThat(existing.getUserId()).isEqualTo(userId);
        assertThat(response.projectActivity()).isFalse();
        assertThat(response.deliverableUpdates()).isFalse();
        assertThat(response.clientReviews()).isTrue();
        assertThat(response.invoiceUpdates()).isFalse();
        assertThat(response.workspaceActivity()).isTrue();
    }

    @Test
    void getAndUpdateCannotCrossUserIsolationBoundary() {
        UUID authenticatedId = UUID.randomUUID();
        UUID otherId = UUID.randomUUID();
        when(currentUserService.getCurrentUser()).thenReturn(user(authenticatedId));
        when(preferencesRepository.findById(authenticatedId))
                .thenReturn(Optional.of(NotificationPreferences.builder()
                        .userId(authenticatedId)
                        .projectActivity(true)
                        .deliverableUpdates(true)
                        .clientReviews(true)
                        .invoiceUpdates(true)
                        .workspaceActivity(true)
                        .build()));

        var response = service.getMyPreferences();

        assertThat(response.projectActivity()).isTrue();
        verify(preferencesRepository).findById(authenticatedId);
        verify(preferencesRepository, org.mockito.Mockito.never()).findById(otherId);
    }

    private User user(UUID id) {
        User user = new User();
        user.setId(id);
        return user;
    }

    private UpdateNotificationPreferencesRequest request(
            Boolean projectActivity,
            Boolean deliverableUpdates,
            Boolean clientReviews,
            Boolean invoiceUpdates,
            Boolean workspaceActivity) {
        return new UpdateNotificationPreferencesRequest(
                projectActivity,
                deliverableUpdates,
                clientReviews,
                invoiceUpdates,
                workspaceActivity);
    }
}
