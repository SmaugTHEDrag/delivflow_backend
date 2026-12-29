package com.example.delivflowbackend.projecttemplate.cache;

import com.example.delivflowbackend.projecttemplate.dto.ProjectTemplateResponse;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProjectTemplateCacheServiceTest {
    @Mock private StringRedisTemplate redis;
    @Mock private ValueOperations<String, String> valueOperations;

    private ProjectTemplateCacheProperties properties;
    private ProjectTemplateCacheService service;

    @BeforeEach
    void setUp() {
        properties = new ProjectTemplateCacheProperties();
        properties.setEnabled(true);
        properties.setEnvironment("test");
        properties.setListTtl(Duration.ofMinutes(5));
        properties.setDetailTtl(Duration.ofMinutes(5));
        service = new ProjectTemplateCacheService(
                redis,
                JsonMapper.builder().findAndAddModules().build(),
                properties,
                new SimpleMeterRegistry());
    }

    @Test
    void cacheHitReturnsItemAndMissFallsBack() {
        UUID workspaceId = UUID.randomUUID();
        UUID templateId = UUID.randomUUID();
        ProjectTemplateResponse response = response(workspaceId, templateId);
        when(redis.opsForValue()).thenReturn(valueOperations);
        try {
            when(valueOperations.get(anyString())).thenReturn(
                    JsonMapper.builder().findAndAddModules().build().writeValueAsString(response));
        } catch (Exception exception) {
            throw new AssertionError(exception);
        }

        assertThat(service.getItem(workspaceId, templateId)).contains(response);

        when(valueOperations.get(anyString())).thenReturn(null);
        assertThat(service.getItem(workspaceId, templateId)).isEmpty();
    }

    @Test
    void redisFailureFallsBackToDatabaseCandidate() {
        UUID workspaceId = UUID.randomUUID();
        UUID templateId = UUID.randomUUID();
        when(redis.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(anyString()))
                .thenThrow(new RedisConnectionFailureException("test outage"));

        assertThat(service.getItem(workspaceId, templateId)).isEmpty();
    }

    @Test
    void disabledCacheDoesNotContactRedis() {
        properties.setEnabled(false);

        assertThat(service.getItem(UUID.randomUUID(), UUID.randomUUID())).isEmpty();
    }

    @Test
    void putAndEvictionUseWorkspaceAwareKeys() {
        UUID workspaceId = UUID.randomUUID();
        UUID templateId = UUID.randomUUID();
        ProjectTemplateResponse response = response(workspaceId, templateId);
        when(redis.opsForValue()).thenReturn(valueOperations);

        service.putItem(workspaceId, templateId, response);
        service.evictItem(workspaceId, templateId);

        verify(valueOperations).set(
                org.mockito.ArgumentMatchers.contains(
                        "workspace:" + workspaceId + ":project-template:item:" + templateId),
                anyString(),
                org.mockito.ArgumentMatchers.eq(Duration.ofMinutes(5)));
        verify(redis).delete(org.mockito.ArgumentMatchers.contains(
                "workspace:" + workspaceId + ":project-template:item:" + templateId));
    }

    private ProjectTemplateResponse response(UUID workspaceId, UUID templateId) {
        return new ProjectTemplateResponse(
                templateId,
                workspaceId,
                "Website",
                "Reusable setup",
                "Website",
                "Launch",
                UUID.randomUUID(),
                Instant.parse("2026-12-13T00:00:00Z"),
                Instant.parse("2026-12-13T00:00:00Z"));
    }
}
