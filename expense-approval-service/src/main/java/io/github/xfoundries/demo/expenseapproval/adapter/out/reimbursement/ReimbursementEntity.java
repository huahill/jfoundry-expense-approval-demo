package io.github.xfoundries.demo.expenseapproval.adapter.out.reimbursement;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/// One reimbursement process per approved claim, linking the claim to its workflow instance.
@Entity
@Table(name = "claim_reimbursement")
public class ReimbursementEntity {

    @Id
    @Column(name = "claim_id")
    private String claimId;

    @Column(name = "workflow_id", nullable = false, unique = true)
    private String workflowId;

    @Column
    private String outcome;

    @Column(name = "settled_at")
    private Instant settledAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ReimbursementEntity() {
    }

    public ReimbursementEntity(String claimId, String workflowId, Instant approvedAt) {
        this.claimId = claimId;
        this.workflowId = workflowId;
        this.createdAt = approvedAt;
        this.updatedAt = approvedAt;
    }

    public String claimId() {
        return claimId;
    }

    public String workflowId() {
        return workflowId;
    }

    public String outcome() {
        return outcome;
    }

    public Instant settledAt() {
        return settledAt;
    }

    public void settle(String outcome, Instant settledAt) {
        this.outcome = outcome;
        this.settledAt = settledAt;
        this.updatedAt = settledAt;
    }
}
