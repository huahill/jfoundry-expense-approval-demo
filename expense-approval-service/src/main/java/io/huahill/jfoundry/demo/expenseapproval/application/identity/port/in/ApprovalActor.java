package io.huahill.jfoundry.demo.expenseapproval.application.identity.port.in;

/// Who issues a request, as the inbound contracts name the actor: a user id and the role the
/// request carries. The application translates the user id into the domain's user id.
public record ApprovalActor(String userId, ApprovalRole role) {

    public ApprovalActor {
        if (userId == null || userId.isBlank() || role == null) {
            throw new IllegalArgumentException("ApprovalActor user id and role are required");
        }
    }
}
