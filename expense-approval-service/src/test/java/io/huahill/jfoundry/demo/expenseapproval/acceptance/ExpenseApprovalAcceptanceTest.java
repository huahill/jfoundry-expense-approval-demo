package io.huahill.jfoundry.demo.expenseapproval.acceptance;

import java.math.BigDecimal;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import io.huahill.jfoundry.demo.boot.ExpenseApprovalApplication;
import io.huahill.jfoundry.demo.expenseapproval.support.PostgreSqlIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
        classes = ExpenseApprovalApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class ExpenseApprovalAcceptanceTest extends PostgreSqlIntegrationTest {

    @Autowired TestRestTemplate rest;
    @Autowired ObjectMapper objectMapper;

    @Test
    void smallClaimCompletesAfterManagerApproval() throws Exception {
        String id = createAndSubmit("small", "employee-small", "2000.00");

        assertStatus(post(path(id, "manager-approval"), null, "manager-1", "MANAGER"),
                HttpStatus.NO_CONTENT);

        JsonNode detail = detail(id, "employee-small", "EMPLOYEE");
        assertThat(detail.path("state").asString()).isEqualTo("APPROVED");
        assertThat(detail.path("actions")).hasSize(2);
    }

    @Test
    void highValueClaimCompletesAfterManagerAndFinanceApproval() throws Exception {
        String id = createAndSubmit("high", "employee-high", "2000.01");

        assertStatus(post(path(id, "manager-approval"), null, "manager-high", "MANAGER"),
                HttpStatus.NO_CONTENT);
        assertThat(detail(id, "finance-high", "FINANCE").path("state").asString())
                .isEqualTo("PENDING_FINANCE");

        assertStatus(post(path(id, "finance-approval"), null, "finance-high", "FINANCE"),
                HttpStatus.NO_CONTENT);
        assertThat(detail(id, "employee-high", "EMPLOYEE").path("state").asString())
                .isEqualTo("APPROVED");
    }

    @Test
    void rejectedClaimCanBeReopenedEditedResubmittedAndWithdrawn() throws Exception {
        String user = "employee-reopen";
        String id = createAndSubmit("reopen", user, "100.00");
        assertStatus(post(path(id, "rejection"), Map.of("reason", "Wrong category"),
                "manager-reopen", "MANAGER"), HttpStatus.NO_CONTENT);
        assertStatus(post(path(id, "reopen"), null, user, "EMPLOYEE"), HttpStatus.NO_CONTENT);

        String itemId = detail(id, user, "EMPLOYEE").path("items").get(0).path("id").asString();
        Map<String, Object> update = item("120.00");
        assertStatus(exchange(path(id, "items/" + itemId), HttpMethod.PUT, update, user, "EMPLOYEE"),
                HttpStatus.NO_CONTENT);
        assertStatus(post(path(id, "submit"), null, user, "EMPLOYEE"), HttpStatus.NO_CONTENT);
        assertStatus(post(path(id, "withdraw"), null, user, "EMPLOYEE"), HttpStatus.NO_CONTENT);

        JsonNode detail = detail(id, user, "EMPLOYEE");
        assertThat(detail.path("state").asString()).isEqualTo("WITHDRAWN");
        assertThat(detail.path("total").decimalValue()).isEqualByComparingTo("120.00");
        assertThat(detail.path("actions").findValuesAsString("type"))
                .containsExactly("SUBMITTED", "REJECTED", "REOPENED", "SUBMITTED", "WITHDRAWN");
    }

    @Test
    void selfApprovalAndSkippedStageReturnBusinessProblems() throws Exception {
        String user = "employee-invalid";
        String id = createAndSubmit("invalid", user, "2000.01");

        ResponseEntity<String> selfApproval = post(
                path(id, "manager-approval"), null, user, "MANAGER");
        assertStatus(selfApproval, HttpStatus.UNPROCESSABLE_CONTENT);
        JsonNode problem = objectMapper.readTree(selfApproval.getBody());
        // The domain raises a stable code; the message catalog turns it into caller-facing text.
        assertThat(problem.path("code").asString()).isEqualTo("claim.approval.self_approval_forbidden");
        assertThat(problem.path("detail").asString())
                .isEqualTo("A claimant cannot approve or reject their own claim.");

        ResponseEntity<String> skippedFinance = post(
                path(id, "finance-approval"), null, "finance-invalid", "FINANCE");
        assertStatus(skippedFinance, HttpStatus.CONFLICT);
        assertThat(objectMapper.readTree(skippedFinance.getBody()).path("code").asString())
                .isEqualTo("statemachine.transition.undefined");
    }

    @Test
    void creatingAClaimIsIdempotentPerKey() throws Exception {
        String user = "employee-idempotent";
        String key = UUID.randomUUID().toString();

        ResponseEntity<String> first = createClaim("Idempotent claim", user, "EMPLOYEE", key);
        assertStatus(first, HttpStatus.CREATED);
        ResponseEntity<String> replay = createClaim("Idempotent claim", user, "EMPLOYEE", key);
        assertStatus(replay, HttpStatus.CREATED);
        assertThat(replay.getHeaders().getLocation()).isEqualTo(first.getHeaders().getLocation());

        // The same key with different input is not a retry and must not create a second claim.
        ResponseEntity<String> conflict = createClaim("Another claim", user, "EMPLOYEE", key);
        assertStatus(conflict, HttpStatus.CONFLICT);
        assertThat(objectMapper.readTree(conflict.getBody()).path("code").asString())
                .isEqualTo("idempotency.key-conflict");
    }

    @Test
    void aRejectedCreationDoesNotReserveItsKey() {
        String user = "employee-rejected";
        String key = UUID.randomUUID().toString();

        // A manager may not create a claim, so the whole command rolls back, its record included.
        ResponseEntity<String> rejected = createClaim("Rejected claim", user, "MANAGER", key);
        assertStatus(rejected, HttpStatus.BAD_REQUEST);

        assertStatus(createClaim("Rejected claim", user, "EMPLOYEE", key), HttpStatus.CREATED);
    }

    private String createAndSubmit(String suffix, String user, String amount) {
        ResponseEntity<String> created = createClaim(
                "Claim " + suffix, user, "EMPLOYEE", UUID.randomUUID().toString());
        assertStatus(created, HttpStatus.CREATED);
        URI location = created.getHeaders().getLocation();
        assertThat(location).isNotNull();
        String id = location.getPath().substring(location.getPath().lastIndexOf('/') + 1);

        assertStatus(post(path(id, "items"), item(amount), user, "EMPLOYEE"),
                HttpStatus.NO_CONTENT);
        assertStatus(post(path(id, "submit"), null, user, "EMPLOYEE"),
                HttpStatus.NO_CONTENT);
        return id;
    }

    private ResponseEntity<String> createClaim(String title, String user, String role, String idempotencyKey) {
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-User-Id", user);
        headers.set("X-User-Role", role);
        headers.set("Idempotency-Key", idempotencyKey);
        headers.setContentType(MediaType.APPLICATION_JSON);
        return rest.exchange("/api/claims", HttpMethod.POST,
                new HttpEntity<>(Map.of("title", title), headers), String.class);
    }

    private JsonNode detail(String id, String user, String role) throws Exception {
        ResponseEntity<String> response = exchange(
                "/api/claims/" + id, HttpMethod.GET, null, user, role);
        assertStatus(response, HttpStatus.OK);
        return objectMapper.readTree(response.getBody());
    }

    private ResponseEntity<String> post(
            String path, Object body, String user, String role) {
        return exchange(path, HttpMethod.POST, body, user, role);
    }

    private ResponseEntity<String> exchange(
            String path, HttpMethod method, Object body, String user, String role) {
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-User-Id", user);
        headers.set("X-User-Role", role);
        headers.setContentType(MediaType.APPLICATION_JSON);
        return rest.exchange(path, method, new HttpEntity<>(body, headers), String.class);
    }

    private static Map<String, Object> item(String amount) {
        return Map.of(
                "expenseDate", "2026-07-10",
                "category", "TRAVEL",
                "amount", new BigDecimal(amount),
                "description", "Taxi",
                "receiptReference", "receipt-1");
    }

    private static String path(String id, String action) {
        return "/api/claims/" + id + "/" + action;
    }

    private static void assertStatus(ResponseEntity<?> response, HttpStatus status) {
        assertThat(response.getStatusCode()).isEqualTo(status);
    }
}
