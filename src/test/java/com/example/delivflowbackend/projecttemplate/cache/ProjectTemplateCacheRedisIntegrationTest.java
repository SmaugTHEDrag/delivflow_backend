package com.example.delivflowbackend.projecttemplate.cache;

import com.example.delivflowbackend.projecttemplate.dto.ProjectTemplateResponse;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.RedisPassword;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class ProjectTemplateCacheRedisIntegrationTest {
    private static final String REDIS_PASSWORD = "delivflow-test";

    @Test
    void serializesAndReadsProjectTemplateResponseFromIsolatedRedis() throws Exception {
        assumeTrue(DockerClientFactory.instance().isDockerAvailable(),
                "Docker daemon is not available");

        try (GenericContainer<?> redisContainer = new GenericContainer<>(
                DockerImageName.parse("redis:8-alpine"))
                .withExposedPorts(6379)
                .withCommand("redis-server", "--requirepass", REDIS_PASSWORD)
                .waitingFor(Wait.forListeningPort())) {
            redisContainer.start();

            RedisStandaloneConfiguration configuration =
                    new RedisStandaloneConfiguration(
                            redisContainer.getHost(), redisContainer.getMappedPort(6379));
            configuration.setPassword(RedisPassword.of(REDIS_PASSWORD));
            LettuceConnectionFactory connectionFactory =
                    new LettuceConnectionFactory(configuration);
            connectionFactory.afterPropertiesSet();

            StringRedisTemplate redis = new StringRedisTemplate(connectionFactory);
            ProjectTemplateCacheProperties properties = new ProjectTemplateCacheProperties();
            properties.setEnabled(true);
            properties.setEnvironment("integration");
            properties.setDetailTtl(Duration.ofMillis(200));

            ProjectTemplateCacheService service = new ProjectTemplateCacheService(
                    redis,
                    JsonMapper.builder().findAndAddModules().build(),
                    properties,
                    new SimpleMeterRegistry());
            UUID workspaceId = UUID.randomUUID();
            UUID templateId = UUID.randomUUID();
            ProjectTemplateResponse response = new ProjectTemplateResponse(
                    templateId,
                    workspaceId,
                    "Website",
                    "Reusable setup",
                    "Website",
                    "Launch",
                    UUID.randomUUID(),
                    Instant.parse("2026-12-13T00:00:00Z"),
                    Instant.parse("2026-12-13T00:00:00Z"));

            service.putItem(workspaceId, templateId, response);

            assertThat(service.getItem(workspaceId, templateId)).contains(response);

            Thread.sleep(500);
            assertThat(service.getItem(workspaceId, templateId)).isEmpty();

            properties.setDetailTtl(Duration.ofMinutes(5));
            UUID otherWorkspaceId = UUID.randomUUID();
            service.putItem(workspaceId, templateId, response);
            assertThat(service.getItem(otherWorkspaceId, templateId)).isEmpty();

            service.evictItem(workspaceId, templateId);
            assertThat(service.getItem(workspaceId, templateId)).isEmpty();

            properties.setDetailTtl(Duration.ofMinutes(5));
            service.putItem(workspaceId, templateId, response);
            ExecutorService executor = Executors.newFixedThreadPool(8);
            List<Callable<Boolean>> reads = new ArrayList<>();
            for (int i = 0; i < 32; i++) {
                reads.add(() -> service.getItem(workspaceId, templateId)
                        .map(response::equals)
                        .orElse(false));
            }
            List<Future<Boolean>> results = executor.invokeAll(reads);
            executor.shutdown();
            for (Future<Boolean> result : results) {
                assertThat(result.get()).isTrue();
            }

            connectionFactory.destroy();
        }
    }
}
