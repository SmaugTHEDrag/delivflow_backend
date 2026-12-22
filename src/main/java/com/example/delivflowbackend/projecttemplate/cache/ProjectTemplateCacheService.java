package com.example.delivflowbackend.projecttemplate.cache;

import com.example.delivflowbackend.projecttemplate.dto.ProjectTemplateResponse;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
public class ProjectTemplateCacheService {
    private static final Logger log = LoggerFactory.getLogger(ProjectTemplateCacheService.class);
    private static final String KEY_NAMESPACE = "delivflow:v1";

    private final StringRedisTemplate redis;
    private final JsonMapper jsonMapper;
    private final ProjectTemplateCacheProperties properties;
    private final MeterRegistry meterRegistry;

    public ProjectTemplateCacheService(
            StringRedisTemplate redis,
            JsonMapper jsonMapper,
            ProjectTemplateCacheProperties properties,
            MeterRegistry meterRegistry) {
        this.redis = redis;
        this.jsonMapper = jsonMapper;
        this.properties = properties;
        this.meterRegistry = meterRegistry;
    }

    public Optional<ProjectTemplateResponse> getItem(UUID workspaceId, UUID templateId) {
        if (!properties.isEnabled()) {
            return Optional.empty();
        }

        Optional<String> value = timedGet("item", itemKey(workspaceId, templateId));
        if (value.isEmpty()) {
            return Optional.empty();
        }

        try {
            ProjectTemplateResponse response = jsonMapper.readValue(
                    value.get(), ProjectTemplateResponse.class);
            cacheHit("item");
            return Optional.of(response);
        } catch (JacksonException | IllegalArgumentException exception) {
            cacheError("serialization");
            cacheFallback();
            log.warn("Project template item cache deserialization failed");
            return Optional.empty();
        }
    }

    public Optional<List<ProjectTemplateResponse>> getList(UUID workspaceId) {
        if (!properties.isEnabled()) {
            return Optional.empty();
        }

        Optional<String> value = timedGet("list", listKey(workspaceId));
        if (value.isEmpty()) {
            return Optional.empty();
        }

        try {
            List<ProjectTemplateResponse> responses = jsonMapper.readValue(
                    value.get(), new TypeReference<>() {
                    });
            cacheHit("list");
            return Optional.of(responses);
        } catch (JacksonException | IllegalArgumentException exception) {
            cacheError("serialization");
            cacheFallback();
            log.warn("Project template list cache deserialization failed");
            return Optional.empty();
        }
    }

    public void putItem(UUID workspaceId, UUID templateId, ProjectTemplateResponse response) {
        if (!properties.isEnabled()) {
            return;
        }

        try {
            String value = jsonMapper.writeValueAsString(response);
            timedSet("item", itemKey(workspaceId, templateId), value, properties.getDetailTtl());
        } catch (JacksonException | IllegalArgumentException exception) {
            cacheError("serialization");
            cacheWriteFailure();
            log.warn("Project template item cache serialization failed");
        }
    }

    public void putList(UUID workspaceId, List<ProjectTemplateResponse> responses) {
        if (!properties.isEnabled()) {
            return;
        }

        try {
            String value = jsonMapper.writeValueAsString(responses);
            timedSet("list", listKey(workspaceId), value, properties.getListTtl());
        } catch (JacksonException | IllegalArgumentException exception) {
            cacheError("serialization");
            cacheWriteFailure();
            log.warn("Project template list cache serialization failed");
        }
    }

    public void evictItem(UUID workspaceId, UUID templateId) {
        evict("item", itemKey(workspaceId, templateId));
    }

    public void evictList(UUID workspaceId) {
        evict("list", listKey(workspaceId));
    }

    private Optional<String> timedGet(String operation, String key) {
        Timer.Sample sample = Timer.start(meterRegistry);
        try {
            String value = redis.opsForValue().get(key);
            sample.stop(operationTimer(operation));
            if (value == null) {
                cacheMiss(operation);
                return Optional.empty();
            }
            return Optional.of(value);
        } catch (DataAccessException exception) {
            sample.stop(operationTimer(operation));
            cacheError("redis");
            cacheFallback();
            log.warn("Project template {} cache read failed; falling back to PostgreSQL",
                    operation);
            return Optional.empty();
        }
    }

    private void timedSet(String operation, String key, String value, Duration ttl) {
        Timer.Sample sample = Timer.start(meterRegistry);
        try {
            redis.opsForValue().set(key, value, ttl);
            sample.stop(operationTimer(operation));
        } catch (DataAccessException exception) {
            sample.stop(operationTimer(operation));
            cacheError("redis");
            cacheWriteFailure();
            log.warn("Project template {} cache write failed", operation);
        }
    }

    private void evict(String operation, String key) {
        if (!properties.isEnabled()) {
            return;
        }

        Timer.Sample sample = Timer.start(meterRegistry);
        try {
            Boolean deleted = redis.delete(key);
            sample.stop(operationTimer(operation));
            evictionCounter("success").increment();
        } catch (DataAccessException exception) {
            sample.stop(operationTimer(operation));
            cacheError("redis");
            evictionCounter("failure").increment();
            log.warn("Project template {} cache eviction failed", operation);
        }
    }

    private String itemKey(UUID workspaceId, UUID templateId) {
        return KEY_NAMESPACE + ":" + properties.getEnvironment()
                + ":workspace:" + workspaceId + ":project-template:item:" + templateId;
    }

    private String listKey(UUID workspaceId) {
        return KEY_NAMESPACE + ":" + properties.getEnvironment()
                + ":workspace:" + workspaceId + ":project-templates:list";
    }

    private Timer operationTimer(String operation) {
        return Timer.builder("delivflow.project_templates.redis.operation")
                .tag("operation", operation)
                .register(meterRegistry);
    }

    private void cacheHit(String operation) {
        Counter.builder("delivflow.project_templates.cache.hits")
                .tag("operation", operation)
                .register(meterRegistry)
                .increment();
    }

    private void cacheMiss(String operation) {
        Counter.builder("delivflow.project_templates.cache.misses")
                .tag("operation", operation)
                .register(meterRegistry)
                .increment();
    }

    private void cacheError(String operation) {
        Counter.builder("delivflow.project_templates.cache.errors")
                .tag("operation", operation)
                .register(meterRegistry)
                .increment();
    }

    private void cacheFallback() {
        Counter.builder("delivflow.project_templates.cache.fallbacks")
                .register(meterRegistry)
                .increment();
    }

    private void cacheWriteFailure() {
        Counter.builder("delivflow.project_templates.cache.write_failures")
                .register(meterRegistry)
                .increment();
    }

    private Counter evictionCounter(String outcome) {
        return Counter.builder("delivflow.project_templates.cache.evictions")
                .tag("outcome", outcome)
                .register(meterRegistry);
    }
}
