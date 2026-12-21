package io.huahill.jfoundry.demo.expenseapproval.application.claim.query.failure;

import io.huahill.jfoundry.application.exception.ApplicationException;

public final class ClaimAccessDeniedException extends ApplicationException {

    public ClaimAccessDeniedException(String message) {
        super(message);
    }
}
