package io.huahill.jfoundry.demo.e2e;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import io.huahill.jfoundry.demo.boot.ExpenseApprovalApplication;
import io.huahill.jfoundry.demo.payment.boot.PaymentProcessorSimulatorApplication;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.server.servlet.context.ServletWebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@Testcontainers
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
abstract class AbstractExpenseApprovalMessagingEndToEndTest {

    private static final String EMPLOYEE_ID = "employee-payment-success";

    @Container
    protected static final PostgreSQLContainer EXPENSE_DATABASE =
            new PostgreSQLContainer("postgres:17-alpine");

    @Container
    protected static final PostgreSQLContainer PAYMENT_DATABASE =
            new PostgreSQLContainer("postgres:17-alpine");

    @Container
    protected static final GenericContainer<?> REDIS =
            new GenericContainer<>("redis:8-alpine").withExposedPorts(6379);

    @Container
    protected static final KafkaContainer KAFKA =
            new KafkaContainer("apache/kafka-native:3.9.1");

    private final HttpClient http = HttpClient.newHttpClient();

    protected ObjectMapper objectMapper;
    protected URI expenseBaseUri;

    @BeforeAll
    final void startApplications() throws Exception {
        startApplicationsForTest();
    }

    @AfterAll
    final void stopApplications() throws Exception {
        stopApplicationsForTest();
    }

    protected abstract void startApplicationsForTest() throws Exception;

    protected abstract void stopApplicationsForTest() throws Exception;

    @Test
    void approvedClaimIsEventuallyProjectedAsPaid() throws Exception {
        String claimId = createAndApproveClaim(EMPLOYEE_ID, new BigDecimal("1000.00"));

        JsonNode detail = awaitPaymentStatus(claimId, EMPLOYEE_ID, "PAID");

        assertThat(detail.path("state").asString()).isEqualTo("APPROVED");
        assertThat(detail.path("payment").path("paymentReference").asString())
                .isEqualTo("PAY-" + claimId);
        awaitSettledReimbursement(claimId, "PAID");
    }

    @Test
    void paymentAboveSinglePaymentLimitIsEventuallyProjectedAsFailed() throws Exception {
        String employeeId = "employee-payment-failure";
        String claimId = createAndApproveClaim(employeeId, new BigDecimal("8000.01"));

        JsonNode detail = awaitPaymentStatus(claimId, employeeId, "FAILED");

        assertThat(detail.path("state").asString()).isEqualTo("APPROVED");
        assertThat(detail.path("payment").path("failureCode").asString())
                .isEqualTo("SINGLE_PAYMENT_LIMIT_EXCEEDED");
        assertThat(detail.path("payment").path("paymentReference").isNull()).isTrue();
        // A failed payment is still a result: the reimbursement workflow settles with that outcome.
        awaitSettledReimbursement(claimId, "FAILED");
    }

    @Test
    void duplicateApprovalDeliveryIsHandledOnceByPaymentInbox() throws Exception {
        String employeeId = "employee-duplicate-delivery";
        String claimId = createAndApproveClaim(employeeId, new BigDecimal("1200.00"));
        awaitPaymentStatus(claimId, employeeId, "PAID");

        String outboxEventId = approvalOutboxEventId(claimId);
        // Mapped Outbox rows receive a derived event_id. Inbox idempotency uses the
        // source event id carried by the integration envelope.
        String messageId = approvalMessageId(claimId);
        assertThat(paymentInboxCount(messageId)).isEqualTo(1);
        assertThat(paymentResultOutboxCount(claimId)).isEqualTo(1);

        requeueApprovalEvent(outboxEventId);
        awaitCondition("approval Outbox message to be republished", () ->
                "PUBLISHED".equals(expenseOutboxStatus(outboxEventId)));
        Thread.sleep(500);

        assertThat(paymentInboxCount(messageId)).isEqualTo(1);
        assertThat(paymentResultOutboxCount(claimId)).isEqualTo(1);
    }

    @Test
    void concurrentFinalApprovalsCannotExceedMonthlyLimit() throws Exception {
        String employeeId = "employee-concurrent-limit";
        String firstClaim = createAwaitingFinanceApproval(employeeId, new BigDecimal("6000.00"));
        String secondClaim = createAwaitingFinanceApproval(employeeId, new BigDecimal("6000.00"));
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            Future<HttpResponse<String>> first = executor.submit(() ->
                    approveByFinanceWhenReleased(firstClaim, ready, start));
            Future<HttpResponse<String>> second = executor.submit(() ->
                    approveByFinanceWhenReleased(secondClaim, ready, start));
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            List<Integer> statuses = List.of(
                    first.get(10, TimeUnit.SECONDS).statusCode(),
                    second.get(10, TimeUnit.SECONDS).statusCode());
            assertThat(statuses).containsExactlyInAnyOrder(204, 422);
        } finally {
            start.countDown();
            executor.shutdownNow();
        }

        List<String> states = List.of(
                claimDetail(firstClaim, employeeId).path("state").asString(),
                claimDetail(secondClaim, employeeId).path("state").asString());
        assertThat(states).containsExactlyInAnyOrder("APPROVED", "PENDING_FINANCE");
        assertThat(approvalOutboxCount(firstClaim) + approvalOutboxCount(secondClaim)).isEqualTo(1);
    }

    @Test
    void rejectedOverLimitApprovalDoesNotWriteOutbox() throws Exception {
        String employeeId = "employee-sequential-limit";
        createAndApproveClaim(employeeId, new BigDecimal("7000.00"));
        String overLimitClaim = createAwaitingFinanceApproval(
                employeeId, new BigDecimal("4000.00"));
        assertThat(approvalOutboxCount(overLimitClaim)).isZero();

        HttpResponse<String> response = send(
                "POST", "/api/claims/" + overLimitClaim + "/finance-approval",
                "finance-1", "FINANCE", null);

        assertThat(response.statusCode()).withFailMessage(response.body()).isEqualTo(422);
        assertThat(claimDetail(overLimitClaim, employeeId).path("state").asString())
                .isEqualTo("PENDING_FINANCE");
        assertThat(approvalOutboxCount(overLimitClaim)).isZero();
    }

    @Test
    void claimCreationAnswersARepeatedKeyWithTheSameClaim() throws Exception {
        String employeeId = "employee-idempotent-create";
        String key = UUID.randomUUID().toString();

        HttpResponse<String> first = createClaim(employeeId, "E2E idempotent expense", key);
        assertThat(first.statusCode()).withFailMessage(first.body()).isEqualTo(201);
        HttpResponse<String> replay = createClaim(employeeId, "E2E idempotent expense", key);
        assertThat(replay.statusCode()).withFailMessage(replay.body()).isEqualTo(201);
        assertThat(replay.headers().firstValue("Location"))
                .isEqualTo(first.headers().firstValue("Location"));
        String claimId = URI.create(first.headers().firstValue("Location").orElseThrow())
                .getPath().replace("/api/claims/", "");
        // The completed record keeps the first claim id, so the replay writes no second claim.
        assertThat(queryString(EXPENSE_DATABASE,
                "select result_payload from jfoundry_idempotency_record where idempotency_key = ?", key))
                .isEqualTo(claimId);
        assertThat(queryInt(EXPENSE_DATABASE,
                "select count(*) from expense_claim where claimant_id = ? and title = ?",
                employeeId, "E2E idempotent expense")).isEqualTo(1);

        // The same key with a different title is a conflict, not a retry.
        HttpResponse<String> conflict = createClaim(employeeId, "E2E different expense", key);
        assertThat(conflict.statusCode()).withFailMessage(conflict.body()).isEqualTo(409);
        assertThat(objectMapper.readTree(conflict.body()).path("code").asString())
                .isEqualTo("idempotency.key-conflict");
    }

    protected String createAndApproveClaim(String employeeId, BigDecimal amount) throws Exception {
        String claimId = createReadyForManagerApproval(employeeId, amount);
        assertStatus(send("POST", "/api/claims/" + claimId + "/manager-approval",
                "manager-1", "MANAGER", null), 204);
        if (amount.compareTo(new BigDecimal("2000.00")) > 0) {
            assertStatus(send("POST", "/api/claims/" + claimId + "/finance-approval",
                    "finance-1", "FINANCE", null), 204);
        }
        return claimId;
    }

    private String createAwaitingFinanceApproval(String employeeId, BigDecimal amount) throws Exception {
        String claimId = createReadyForManagerApproval(employeeId, amount);
        assertStatus(send("POST", "/api/claims/" + claimId + "/manager-approval",
                "manager-1", "MANAGER", null), 204);
        assertThat(claimDetail(claimId, employeeId).path("state").asString())
                .isEqualTo("PENDING_FINANCE");
        return claimId;
    }

    private String createReadyForManagerApproval(String employeeId, BigDecimal amount) throws Exception {
        HttpResponse<String> created = createClaim(employeeId, "E2E expense", UUID.randomUUID().toString());
        assertThat(created.statusCode()).isEqualTo(201);
        String claimId = URI.create(created.headers().firstValue("Location").orElseThrow())
                .getPath().replace("/api/claims/", "");

        String item = objectMapper.createObjectNode()
                .put("expenseDate", LocalDate.now().toString())
                .put("category", "TRAVEL")
                .put("amount", amount)
                .put("description", "E2E verification")
                .toString();
        assertStatus(send("POST", "/api/claims/" + claimId + "/items",
                employeeId, "EMPLOYEE", item), 204);
        assertStatus(send("POST", "/api/claims/" + claimId + "/submit",
                employeeId, "EMPLOYEE", null), 204);
        return claimId;
    }

    private HttpResponse<String> createClaim(String employeeId, String title, String idempotencyKey)
            throws Exception {
        HttpRequest request = HttpRequest.newBuilder(expenseBaseUri.resolve("/api/claims"))
                .timeout(Duration.ofSeconds(10))
                .header("X-User-Id", employeeId)
                .header("X-User-Role", "EMPLOYEE")
                .header("Idempotency-Key", idempotencyKey)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(
                        objectMapper.createObjectNode().put("title", title))))
                .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> approveByFinanceWhenReleased(
            String claimId, CountDownLatch ready, CountDownLatch start) throws Exception {
        ready.countDown();
        if (!start.await(5, TimeUnit.SECONDS)) {
            throw new IllegalStateException("Timed out waiting to start concurrent approvals");
        }
        return send("POST", "/api/claims/" + claimId + "/finance-approval",
                "finance-1", "FINANCE", null);
    }

    private JsonNode claimDetail(String claimId, String employeeId) throws Exception {
        HttpResponse<String> response = send(
                "GET", "/api/claims/" + claimId, employeeId, "EMPLOYEE", null);
        assertStatus(response, 200);
        return objectMapper.readTree(response.body());
    }

    private JsonNode awaitPaymentStatus(String claimId, String employeeId, String expected) throws Exception {
        long deadline = System.nanoTime() + Duration.ofSeconds(20).toNanos();
        JsonNode last = null;
        while (System.nanoTime() < deadline) {
            HttpResponse<String> response = send(
                    "GET", "/api/claims/" + claimId, employeeId, "EMPLOYEE", null);
            if (response.statusCode() == 200) {
                last = objectMapper.readTree(response.body());
                if (expected.equals(last.path("payment").path("status").asString())) {
                    return last;
                }
            }
            Thread.sleep(100);
        }
        throw new AssertionError("Payment status did not become " + expected + "; last detail=" + last);
    }

    private HttpResponse<String> send(
            String method, String path, String userId, String role, String body) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(expenseBaseUri.resolve(path))
                .timeout(Duration.ofSeconds(10))
                .header("X-User-Id", userId)
                .header("X-User-Role", role);
        if (body == null) {
            request.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            request.header("Content-Type", "application/json")
                    .method(method, HttpRequest.BodyPublishers.ofString(body));
        }
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static void assertStatus(HttpResponse<String> response, int expected) {
        assertThat(response.statusCode()).withFailMessage(response.body()).isEqualTo(expected);
    }

    private static String approvalOutboxEventId(String claimId) throws Exception {
        return queryString(
                EXPENSE_DATABASE,
                "select event_id from jfoundry_outbox_event "
                        + "where aggregate_id = ? and payload_type = 'expense-approval.claim-approved.v1'",
                claimId);
    }

    private String approvalMessageId(String claimId) throws Exception {
        String payload = queryString(
                EXPENSE_DATABASE,
                "select payload_json from jfoundry_outbox_event "
                        + "where aggregate_id = ? and payload_type = 'expense-approval.claim-approved.v1'",
                claimId);
        String messageId = objectMapper.readTree(payload).path("eventId").asString();
        assertThat(messageId).isNotBlank();
        return messageId;
    }

    private static String expenseOutboxStatus(String eventId) throws Exception {
        return queryString(
                EXPENSE_DATABASE,
                "select status from jfoundry_outbox_event where event_id = ?",
                eventId);
    }

    private static int paymentInboxCount(String eventId) throws Exception {
        return queryInt(
                PAYMENT_DATABASE,
                "select count(*) from jfoundry_inbox_message where message_id = ?",
                eventId);
    }

    private static int paymentResultOutboxCount(String claimId) throws Exception {
        return queryInt(
                PAYMENT_DATABASE,
                "select count(*) from jfoundry_outbox_event where payload_key = ?",
                claimId);
    }

    protected static int approvalOutboxCount(String claimId) throws Exception {
        return queryInt(
                EXPENSE_DATABASE,
                "select count(*) from jfoundry_outbox_event "
                        + "where aggregate_id = ? and payload_type = 'expense-approval.claim-approved.v1'",
                claimId);
    }

    /// The reimbursement of the claim succeeded and its record was settled with the payment outcome.
    private void awaitSettledReimbursement(String claimId, String outcome) throws Exception {
        awaitCondition("the reimbursement workflow to settle as " + outcome, () -> 1 == queryInt(
                EXPENSE_DATABASE,
                """
                select count(*) from claim_reimbursement r
                  join jfoundry_workflow w on w.id = r.workflow_id
                 where r.claim_id = ? and w.workflow_status = 'SUCCEEDED'
                   and r.outcome = ? and r.settled_at is not null
                """,
                claimId, outcome));
    }

    private static void requeueApprovalEvent(String eventId) throws Exception {
        try (Connection connection = connection(EXPENSE_DATABASE);
             PreparedStatement statement = connection.prepareStatement("""
                     update jfoundry_outbox_event
                        set status = 'PENDING', retry_count = 0, error_message = null,
                            last_attempt_at = null, next_retry_at = null, updated_at = now()
                      where event_id = ?
                     """)) {
            statement.setString(1, eventId);
            assertThat(statement.executeUpdate()).isEqualTo(1);
        }
    }

    private static String queryString(
            PostgreSQLContainer database, String sql, String argument) throws Exception {
        try (Connection connection = connection(database);
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, argument);
            try (ResultSet result = statement.executeQuery()) {
                assertThat(result.next()).isTrue();
                return result.getString(1);
            }
        }
    }

    private static int queryInt(
            PostgreSQLContainer database, String sql, String... arguments) throws Exception {
        try (Connection connection = connection(database);
             PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < arguments.length; i++) {
                statement.setString(i + 1, arguments[i]);
            }
            try (ResultSet result = statement.executeQuery()) {
                assertThat(result.next()).isTrue();
                return result.getInt(1);
            }
        }
    }

    private static Connection connection(PostgreSQLContainer database) throws Exception {
        return DriverManager.getConnection(
                database.getJdbcUrl(), database.getUsername(), database.getPassword());
    }

    private static void awaitCondition(String description, CheckedCondition condition) throws Exception {
        await(description)
                .atMost(Duration.ofSeconds(10))
                .pollInterval(Duration.ofMillis(100))
                .until(condition::matches);
    }

    protected static Map<String, Object> paymentProperties() {
        return Map.ofEntries(
                Map.entry("spring.application.name", "payment-processor-simulator"),
                Map.entry("spring.datasource.url", PAYMENT_DATABASE.getJdbcUrl()),
                Map.entry("spring.datasource.username", PAYMENT_DATABASE.getUsername()),
                Map.entry("spring.datasource.password", PAYMENT_DATABASE.getPassword()),
                Map.entry("spring.flyway.locations", moduleMigrationLocation(
                        "payment-processor-simulator")),
                Map.entry("spring.kafka.bootstrap-servers", KAFKA.getBootstrapServers()),
                Map.entry("spring.kafka.consumer.auto-offset-reset", "earliest"),
                Map.entry("payment-simulator.single-payment-limit.amount", "8000.00"),
                Map.entry("payment-simulator.single-payment-limit.currency", "CNY"),
                Map.entry("payment-simulator.messaging.kafka-listener-enabled", "true"),
                Map.entry("jfoundry.outbox.dispatcher.enabled", "true"),
                Map.entry("jfoundry.outbox.dispatcher.interval", "100ms"),
                Map.entry("spring.autoconfigure.exclude",
                        "org.redisson.spring.starter.RedissonAutoConfigurationV4"),
                Map.entry("spring.jmx.enabled", "false"));
    }

    protected static Map<String, Object> expenseProperties() {
        return Map.ofEntries(
                Map.entry("spring.application.name", "expense-approval-service"),
                Map.entry("server.port", "0"),
                Map.entry("spring.datasource.url", EXPENSE_DATABASE.getJdbcUrl()),
                Map.entry("spring.datasource.username", EXPENSE_DATABASE.getUsername()),
                Map.entry("spring.datasource.password", EXPENSE_DATABASE.getPassword()),
                Map.entry("spring.flyway.locations", moduleMigrationLocation(
                        "expense-approval-service")),
                Map.entry("spring.data.redis.host", REDIS.getHost()),
                Map.entry("spring.data.redis.port", REDIS.getMappedPort(6379)),
                Map.entry("spring.kafka.bootstrap-servers", KAFKA.getBootstrapServers()),
                Map.entry("spring.kafka.consumer.auto-offset-reset", "earliest"),
                Map.entry("expense-approval.messaging.kafka-listener-enabled", "true"),
                Map.entry("jfoundry.outbox.dispatcher.enabled", "true"),
                Map.entry("jfoundry.outbox.dispatcher.interval", "100ms"),
                // Run the reimbursement workflow in this process as well, with a short dispatch scan.
                Map.entry("jfoundry.workflow.worker.enabled", "true"),
                Map.entry("jfoundry.workflow.worker.interval", "100ms"),
                Map.entry("spring.jmx.enabled", "false"));
    }

    protected static String[] asArguments(Map<String, Object> properties) {
        return properties.entrySet().stream()
                .map(entry -> "--" + entry.getKey() + '=' + entry.getValue())
                .toArray(String[]::new);
    }

    protected static String moduleMigrationLocation(String module) {
        Path moduleRoot = Path.of(System.getProperty("user.dir"), "..", module)
                .toAbsolutePath()
                .normalize();
        return "filesystem:" + moduleRoot.resolve("src/main/resources/db/migration");
    }

    @FunctionalInterface
    private interface CheckedCondition {
        boolean matches() throws Exception;
    }
}

class ExpenseApprovalMessagingEndToEndTest extends AbstractExpenseApprovalMessagingEndToEndTest {

    private ConfigurableApplicationContext paymentContext;
    private ServletWebServerApplicationContext expenseContext;

    @Override
    protected void startApplicationsForTest() {
        paymentContext = new SpringApplicationBuilder(PaymentProcessorSimulatorApplication.class)
                .web(WebApplicationType.NONE)
                .run(asArguments(paymentProperties()));
        expenseContext = (ServletWebServerApplicationContext) new SpringApplicationBuilder(
                ExpenseApprovalApplication.class)
                .run(asArguments(expenseProperties()));
        objectMapper = expenseContext.getBean(ObjectMapper.class);
        expenseBaseUri = URI.create("http://localhost:" + expenseContext.getWebServer().getPort());
    }

    @Override
    protected void stopApplicationsForTest() {
        if (expenseContext != null) {
            expenseContext.close();
        }
        if (paymentContext != null) {
            paymentContext.close();
        }
    }
}
