package io.huahill.jfoundry.demo.expenseapproval.adapter.in.web.claim;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.CreateExpenseClaimCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.SubmitExpenseClaimCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.CreateExpenseClaimUseCase;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.SubmitExpenseClaimUseCase;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.query.view.ClaimViews.ClaimSummary;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.query.view.ClaimViews.PageResult;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.query.port.in.ExpenseClaimQueryUseCase;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.query.failure.ClaimAccessDeniedException;
import io.huahill.jfoundry.demo.boot.ExpenseApprovalApplication;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.query.view.ClaimViews.ClaimState;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.view.ClaimId;
import io.huahill.jfoundry.demo.expenseapproval.support.PostgreSqlIntegrationTest;
import io.huahill.jfoundry.application.exception.NotFoundException;
import io.huahill.jfoundry.domain.exception.DomainRuleViolationException;
import io.huahill.jfoundry.domain.exception.DomainStateException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = ExpenseApprovalApplication.class)
@AutoConfigureMockMvc
class ExpenseClaimControllerTest extends PostgreSqlIntegrationTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean CreateExpenseClaimUseCase createExpenseClaim;
    @MockitoBean SubmitExpenseClaimUseCase submitExpenseClaim;
    @MockitoBean ExpenseClaimQueryUseCase expenseClaimQueries;

    @Test
    void createsClaimAndReturnsLocation() throws Exception {
        when(createExpenseClaim.create(any(CreateExpenseClaimCommand.class)))
                .thenReturn(ClaimId.of("claim-1"));

        mockMvc.perform(post("/api/claims")
                        .header("X-User-Id", "employee-1")
                        .header("X-User-Role", "EMPLOYEE")
                        .header("Idempotency-Key", "key-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Customer visit\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/claims/claim-1"));

        ArgumentCaptor<CreateExpenseClaimCommand> command =
                ArgumentCaptor.forClass(CreateExpenseClaimCommand.class);
        verify(createExpenseClaim).create(command.capture());
        assertThat(command.getValue().idempotencyKey()).isEqualTo("key-1");
    }

    @Test
    void missingIdentityHeaderReturnsProblemDetail400() throws Exception {
        mockMvc.perform(post("/api/claims")
                        .header("X-User-Role", "EMPLOYEE")
                        .header("Idempotency-Key", "key-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Customer visit\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void missingOrBlankIdempotencyKeyReturnsProblemDetail400() throws Exception {
        mockMvc.perform(post("/api/claims")
                        .header("X-User-Id", "employee-1")
                        .header("X-User-Role", "EMPLOYEE")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Customer visit\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        mockMvc.perform(post("/api/claims")
                        .header("X-User-Id", "employee-1")
                        .header("X-User-Role", "EMPLOYEE")
                        .header("Idempotency-Key", " ")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Customer visit\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void invalidItemInputReturnsProblemDetail400() throws Exception {
        mockMvc.perform(post("/api/claims/claim-1/items")
                        .header("X-User-Id", "employee-1")
                        .header("X-User-Role", "EMPLOYEE")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"expenseDate":"2026-07-10","category":"TRAVEL",
                                 "amount":0,"description":"Taxi"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void jfoundryDomainExceptionsBecome409And422() throws Exception {
        doThrow(new DomainStateException("Wrong state"))
                .when(submitExpenseClaim).submit(any(SubmitExpenseClaimCommand.class));

        mockMvc.perform(post("/api/claims/claim-1/submit")
                        .header("X-User-Id", "employee-1")
                        .header("X-User-Role", "EMPLOYEE"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        doThrow(new DomainRuleViolationException("Rule rejected"))
                .when(submitExpenseClaim).submit(any(SubmitExpenseClaimCommand.class));
        mockMvc.perform(post("/api/claims/claim-1/submit")
                        .header("X-User-Id", "employee-1")
                        .header("X-User-Role", "EMPLOYEE"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.status").value(422));
    }

    @Test
    void notFoundAndAccessDeniedBecome404And403() throws Exception {
        doThrow(new NotFoundException("Expense claim not found"))
                .doThrow(new ClaimAccessDeniedException("Access denied"))
                .when(expenseClaimQueries).getDetail(any(), any());
        mockMvc.perform(get("/api/claims/missing")
                        .header("X-User-Id", "employee-1")
                        .header("X-User-Role", "EMPLOYEE"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mockMvc.perform(get("/api/claims/claim-2")
                        .header("X-User-Id", "employee-1")
                        .header("X-User-Role", "EMPLOYEE"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void listsOwnedClaimsWithStablePageShape() throws Exception {
        when(expenseClaimQueries.findMine(any(), eq(ClaimState.DRAFT), any()))
                .thenReturn(new PageResult<>(List.of(new ClaimSummary(
                        "claim-1", "employee-1", "Draft", ClaimState.DRAFT,
                        new BigDecimal("0.00"), Instant.parse("2026-07-12T08:00:00Z"))),
                        1, 0, 20));

        mockMvc.perform(get("/api/claims/mine")
                        .header("X-User-Id", "employee-1")
                        .header("X-User-Role", "EMPLOYEE")
                        .queryParam("state", "DRAFT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value("claim-1"))
                .andExpect(jsonPath("$.total").value(1));
    }
}
