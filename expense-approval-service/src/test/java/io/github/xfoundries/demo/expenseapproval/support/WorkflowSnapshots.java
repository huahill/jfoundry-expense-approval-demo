package io.github.xfoundries.demo.expenseapproval.support;

import io.huahill.jfoundry.application.workflow.WorkflowEngine;
import io.huahill.jfoundry.application.workflow.WorkflowSnapshot;

/// Reads a workflow while a worker may write it. The store reads a workflow in several statements
/// and rejects a read that overlapped a write; which exception reports that depends on the
/// statement that saw the change, so any failed read is repeated.
public final class WorkflowSnapshots {

    private static final int READ_RETRIES = 20;

    private WorkflowSnapshots() {
    }

    public static WorkflowSnapshot read(WorkflowEngine engine, String workflowId) {
        RuntimeException rejected = null;
        for (int attempt = 0; attempt < READ_RETRIES; attempt++) {
            try {
                return engine.find(workflowId).orElseThrow();
            } catch (RuntimeException failure) {
                rejected = failure;
            }
        }
        throw rejected;
    }
}
