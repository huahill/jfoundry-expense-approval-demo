package io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.port.in;

/// Business vocabulary of the reimbursement workflow. A workflow instance stores its task keys and
/// handler codes, so these values must stay unchanged while instances are in flight.
public final class ReimbursementPlan {

    /// Code of the workflow definition.
    public static final String DEFINITION_CODE = "claim-reimbursement";

    /// Task that waits for the payment result of the claim.
    public static final String AWAIT_PAYMENT_RESULT_TASK = "await-payment-result";
    /// Task that completes the reimbursement after a payment result arrived.
    public static final String SETTLE_TASK = "settle";

    public static final String AWAIT_PAYMENT_RESULT_HANDLER = "reimbursement.await-payment-result";
    public static final String SETTLE_HANDLER = "reimbursement.settle";

    /// External system that reports the payment result.
    public static final String PAYMENT_SYSTEM = "payment-processor";

    /// Name of the workflow context value that carries the claim id.
    public static final String CLAIM_ID = "claimId";

    private ReimbursementPlan() {
    }
}
