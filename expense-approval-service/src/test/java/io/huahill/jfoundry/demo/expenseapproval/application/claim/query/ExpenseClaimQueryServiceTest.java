package io.huahill.jfoundry.demo.expenseapproval.application.claim.query;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import io.huahill.jfoundry.demo.expenseapproval.application.identity.port.in.ApprovalActor;
import io.huahill.jfoundry.demo.expenseapproval.application.identity.port.in.ApprovalRole;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.query.view.ClaimViews.ClaimDetail;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.query.view.ClaimViews.PageQuery;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.query.port.out.ExpenseClaimViewPort;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.port.in.ClaimId;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.query.failure.ClaimAccessDeniedException;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.query.view.ClaimViews.ClaimState;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseClaimId;
import io.huahill.jfoundry.application.exception.InvalidArgumentException;
import io.huahill.jfoundry.application.exception.NotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExpenseClaimQueryServiceTest {

    @Mock ExpenseClaimViewPort viewPort;
    private ExpenseClaimQueryService service;

    @BeforeEach
    void setUp() {
        service = new ExpenseClaimQueryService(viewPort);
    }

    @Test
    void queueRequiresMatchingRoleBeforeQueryingPort() {
        ApprovalActor employee = new ApprovalActor("employee-1", ApprovalRole.EMPLOYEE);

        assertThatThrownBy(() -> service.findManagerQueue(employee, new PageQuery(0, 20)))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessageContaining("MANAGER");
        verify(viewPort, never()).findPendingManager(new PageQuery(0, 20));
    }

    @Test
    void pageSizeIsBounded() {
        ApprovalActor employee = new ApprovalActor("employee-1", ApprovalRole.EMPLOYEE);

        assertThatThrownBy(() -> service.findMine(employee, null, new PageQuery(0, 101)))
                .isInstanceOf(InvalidArgumentException.class);
    }

    @Test
    void missingDetailBecomesNotFound() {
        ClaimId id = ClaimId.of("missing");
        ApprovalActor employee = new ApprovalActor("employee-1", ApprovalRole.EMPLOYEE);
        when(viewPort.findDetail(ExpenseClaimId.of(id.value()))).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getDetail(employee, id))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void employeeCannotViewAnotherClaimantsDetail() {
        ClaimId id = ClaimId.of("claim-1");
        ApprovalActor employee = new ApprovalActor("employee-1", ApprovalRole.EMPLOYEE);
        when(viewPort.findDetail(ExpenseClaimId.of(id.value()))).thenReturn(Optional.of(detail("employee-2")));

        assertThatThrownBy(() -> service.getDetail(employee, id))
                .isInstanceOf(ClaimAccessDeniedException.class);
    }

    private static ClaimDetail detail(String claimantId) {
        Instant now = Instant.parse("2026-07-12T08:00:00Z");
        return new ClaimDetail(
                "claim-1", claimantId, "Claim", ClaimState.DRAFT,
                new BigDecimal("0.00"), now, now, null, null, List.of(), List.of());
    }
}
