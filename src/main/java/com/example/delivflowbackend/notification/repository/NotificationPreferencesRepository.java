package com.example.delivflowbackend.notification.repository;

import com.example.delivflowbackend.notification.entity.NotificationPreferences;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface NotificationPreferencesRepository extends JpaRepository<NotificationPreferences, UUID> {}
