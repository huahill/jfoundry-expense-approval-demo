package io.github.xfoundries.demo.expenseapproval.application.reimbursement;

import java.util.Objects;
import java.util.Optional;

import io.github.xfoundries.demo.expenseapproval.domain.model.ExpenseClaimId;
import io.huahill.jfoundry.application.ApplicationService;

/// Operator access to the reimbursement process. Unlike the task service, it may depend on the
/// process adapter: the workflow engine never calls it while it is being assembled.
@ApplicationService
public class ReimbursementOperationsService implements ReimbursementOperations {

    private final ReimbursementProcess reimbursementProcess;

    public ReimbursementOperationsService(ReimbursementProcess reimbursementProcess) {
        this.reimbursementProcess = Objects.requireNonNull(reimbursementProcess);
    }

    @Override
    public void restartPaymentWait(ExpenseClaimId claimId) {
        reimbursementProcess.restartPaymentWait(claimId);
    }

    @Override
    public Optional<ReimbursementRecord> find(ExpenseClaimId claimId) {
        return reimbursementProcess.find(claimId);
    }
}
