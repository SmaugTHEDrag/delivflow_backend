package com.example.delivflowbackend.workspace.invitation.email;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

import com.rabbitmq.client.GetResponse;
import javax.sql.DataSource;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.sql.Timestamp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class InvitationEmailInfrastructureIntegrationTest {
    private static final String DATABASE = "invitation_email_test";
    private static final String DATABASE_USER = "invitation_test";
    private static final String DATABASE_PASSWORD = "invitation-test-password";
    private static final String BROKER_USER = "invitation_test";
    private static final String BROKER_PASSWORD = "invitation-test-password";
    private static final String QUEUE = "workspace.invitation.email.test";

    @Test
    void persistsOutboxEventAndPublishesToIsolatedRabbitMq() throws Exception {
        assumeTrue(DockerClientFactory.instance().isDockerAvailable(),
                "Docker daemon is not available");

        try (GenericContainer<?> postgres = new GenericContainer<>(
                DockerImageName.parse("postgres:17-alpine"))
                .withEnv("POSTGRES_DB", DATABASE)
                .withEnv("POSTGRES_USER", DATABASE_USER)
                .withEnv("POSTGRES_PASSWORD", DATABASE_PASSWORD)
                .withExposedPorts(5432)
                .waitingFor(Wait.forListeningPort());
             GenericContainer<?> rabbit = new GenericContainer<>(
                     DockerImageName.parse("rabbitmq:4-management"))
                     .withEnv("RABBITMQ_DEFAULT_USER", BROKER_USER)
                     .withEnv("RABBITMQ_DEFAULT_PASS", BROKER_PASSWORD)
                     .withExposedPorts(5672)
                     .waitingFor(Wait.forLogMessage(".*Server startup complete.*\\n", 1))) {
            postgres.start();
            rabbit.start();

            DataSource dataSource = createDataSource(postgres);
            new ResourceDatabasePopulator(
                    new ClassPathResource("db/migration/V16__workspace_invitation_email.sql"))
                    .execute(dataSource);
            UUID rowId = UUID.randomUUID();
            String eventId = UUID.randomUUID().toString();
            TransactionTemplate transaction = new TransactionTemplate(
                    new DataSourceTransactionManager(dataSource));
            transaction.executeWithoutResult(status -> new org.springframework.jdbc.core.JdbcTemplate(dataSource)
                    .update("""
                            INSERT INTO workspace_invitation_email_outbox
                                (id, event_id, invitation_id, event_type, payload, status,
                                 attempts, next_attempt_at, created_at, updated_at)
                            VALUES (?, ?, ?, ?, ?, ?, 0, ?, ?, ?)
                            """,
                            rowId,
                            eventId,
                            UUID.randomUUID(),
                            "WorkspaceInvitationEmailRequested",
                            "v1:encrypted-test-payload",
                            "PENDING",
                            Timestamp.from(Instant.now()),
                            Timestamp.from(Instant.now()),
                            Timestamp.from(Instant.now())));

            assertThat(new org.springframework.jdbc.core.JdbcTemplate(dataSource)
                    .queryForObject(
                            "SELECT count(*) FROM workspace_invitation_email_outbox WHERE event_id = ?",
                            Integer.class,
                            eventId))
                    .isEqualTo(1);

            CachingConnectionFactory connectionFactory =
                    new CachingConnectionFactory(rabbit.getHost(), rabbit.getMappedPort(5672));
            connectionFactory.setUsername(BROKER_USER);
            connectionFactory.setPassword(BROKER_PASSWORD);
            connectionFactory.setPublisherConfirmType(CachingConnectionFactory.ConfirmType.CORRELATED);
            connectionFactory.setPublisherReturns(true);
            try {
                RabbitAdmin admin = new RabbitAdmin(connectionFactory);
                TopicExchange exchange = new TopicExchange("delivflow.events.test", true, false);
                DirectExchange deadLetterExchange =
                        new DirectExchange("delivflow.dlx.test", true, false);
                Queue queue = QueueBuilder.durable(QUEUE)
                        .withArgument("x-dead-letter-exchange", deadLetterExchange.getName())
                        .withArgument("x-dead-letter-routing-key", "invitation.email.failed")
                        .build();
                Queue deadLetterQueue = new Queue(QUEUE + ".dlq", true);
                admin.declareExchange(exchange);
                admin.declareExchange(deadLetterExchange);
                admin.declareQueue(queue);
                admin.declareQueue(deadLetterQueue);
                admin.declareBinding(BindingBuilder.bind(queue)
                        .to(exchange)
                        .with("workspace.invitation.email.requested"));
                admin.declareBinding(BindingBuilder.bind(deadLetterQueue)
                        .to(deadLetterExchange)
                        .with("invitation.email.failed"));

                RabbitTemplate rabbitTemplate = new RabbitTemplate(connectionFactory);
                rabbitTemplate.setMandatory(true);
                CorrelationData confirmation = new CorrelationData(eventId);
                rabbitTemplate.convertAndSend(
                        exchange.getName(),
                        "workspace.invitation.email.requested",
                        "v1:encrypted-test-payload",
                        confirmation);
                assertThat(confirmation.getFuture().get(10, TimeUnit.SECONDS).isAck()).isTrue();
                rabbitTemplate.execute(channel -> {
                    GetResponse message = channel.basicGet(QUEUE, false);
                    assertThat(message).isNotNull();
                    channel.basicReject(message.getEnvelope().getDeliveryTag(), false);
                    return null;
                });
                assertThat(rabbitTemplate.receiveAndConvert(QUEUE + ".dlq", 5000))
                        .isEqualTo("v1:encrypted-test-payload");
            } finally {
                connectionFactory.destroy();
            }
        }
    }

    private DataSource createDataSource(GenericContainer<?> postgres) {
        DriverManagerDataSource dataSource = new DriverManagerDataSource();
        dataSource.setDriverClassName("org.postgresql.Driver");
        dataSource.setUrl("jdbc:postgresql://" + postgres.getHost() + ":"
                + postgres.getMappedPort(5432) + "/" + DATABASE);
        dataSource.setUsername(DATABASE_USER);
        dataSource.setPassword(DATABASE_PASSWORD);
        return dataSource;
    }
}
