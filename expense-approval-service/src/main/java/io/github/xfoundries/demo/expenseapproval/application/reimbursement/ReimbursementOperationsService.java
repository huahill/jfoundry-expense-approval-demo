package io.github.xfoundries.demo.expenseapproval.application.reimbursement;

import java.util.Objects;
import java.util.Optional;

import io.github.xfoundries.demo.expenseapproval.application.reimbursement.port.in.ReimbursementOperations;
import io.github.xfoundries.demo.expenseapproval.application.reimbursement.port.out.ReimbursementProcessPort;
import io.github.xfoundries.demo.expenseapproval.domain.model.ExpenseClaimId;
import io.huahill.jfoundry.application.ApplicationService;

/// Operator access to the reimbursement process. Unlike the task service, it may depend on the
/// process port: the workflow engine never calls it while it is being assembled.
@ApplicationService
public class ReimbursementOperationsService implements ReimbursementOperations {

    private final ReimbursementProcessPort processPort;

    public ReimbursementOperationsService(ReimbursementProcessPort processPort) {
        this.processPort = Objects.requireNonNull(processPort);
    }

    @Override
    public void restartPaymentWait(ExpenseClaimId claimId) {
        processPort.restartPaymentWait(claimId);
    }

    @Override
    public Optional<ReimbursementRecord> find(ExpenseClaimId claimId) {
        return processPort.find(claimId);
    }
}
