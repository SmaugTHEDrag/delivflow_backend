package com.example.delivflowbackend.performance;

import com.example.delivflowbackend.deliverable.entity.DeliverableStatus;
import com.example.delivflowbackend.deliverable.repository.DeliverableRepository;
import com.example.delivflowbackend.invoice.repository.InvoiceRepository;
import com.example.delivflowbackend.invoice.repository.InvoicePaymentRepository;
import com.example.delivflowbackend.project.repository.ProjectRepository;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "spring.flyway.enabled=true",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.jpa.properties.hibernate.generate_statistics=true"
})
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "DELIVFLOW_TEST_POSTGRES_URL", matches = "jdbc:postgresql:.*")
class Phase11SqlCountTest {

    @Autowired private EntityManagerFactory entityManagerFactory;
    @Autowired private ProjectRepository projectRepository;
    @Autowired private DeliverableRepository deliverableRepository;
    @Autowired private InvoiceRepository invoiceRepository;
    @Autowired private InvoicePaymentRepository invoicePaymentRepository;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @DynamicPropertySource
    static void configurePostgres(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("DELIVFLOW_TEST_POSTGRES_URL"));
        registry.add("spring.datasource.username", () -> System.getenv("DELIVFLOW_TEST_POSTGRES_USERNAME"));
        registry.add("spring.datasource.password", () -> System.getenv("DELIVFLOW_TEST_POSTGRES_PASSWORD"));
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        registry.add("spring.jpa.database-platform", () -> "org.hibernate.dialect.PostgreSQLDialect");
    }

    @Test
    void projectDeliverableAndInvoiceRepositoriesUseBoundedStatements() {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();

        statistics.clear();
        projectRepository.findByWorkspaceIdOrderByCreatedAtAsc(UUID.randomUUID());
        long projectStatements = statistics.getPrepareStatementCount();

        statistics.clear();
        deliverableRepository.summarizeSubmittedByProject(
                List.of(UUID.randomUUID(), UUID.randomUUID()),
                List.of(DeliverableStatus.DRAFT, DeliverableStatus.ARCHIVED));
        long deliverableStatements = statistics.getPrepareStatementCount();

        statistics.clear();
        UUID projectId = UUID.randomUUID();
        invoiceRepository.findByProjectIdOrderByCreatedAtDesc(projectId);
        long invoiceStatements = statistics.getPrepareStatementCount();

        statistics.clear();
        invoicePaymentRepository.sumActiveByInvoiceId(UUID.randomUUID());
        long paymentStatements = statistics.getPrepareStatementCount();

        System.out.printf(
                "P11_SQL_COUNTS project=%d deliverable=%d invoice=%d payment=%d%n",
                projectStatements, deliverableStatements, invoiceStatements, paymentStatements);
        assertThat(projectStatements).isEqualTo(1);
        assertThat(deliverableStatements).isEqualTo(1);
        assertThat(invoiceStatements).isEqualTo(1);
        assertThat(paymentStatements).isEqualTo(1);
    }
}
