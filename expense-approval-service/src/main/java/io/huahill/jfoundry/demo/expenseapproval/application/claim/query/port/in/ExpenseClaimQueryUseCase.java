package io.huahill.jfoundry.demo.expenseapproval.application.claim.query.port.in;

import io.huahill.jfoundry.demo.expenseapproval.application.identity.port.in.ApprovalActor;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.query.view.ClaimViews.ClaimDetail;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.query.view.ClaimViews.ClaimSummary;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.query.view.ClaimViews.PageQuery;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.query.view.ClaimViews.PageResult;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.query.view.ClaimViews.ClaimState;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.port.in.ClaimId;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

@PrimaryPort
public interface ExpenseClaimQueryUseCase {

    PageResult<ClaimSummary> findMine(ApprovalActor actor, ClaimState state, PageQuery page);

    PageResult<ClaimSummary> findManagerQueue(ApprovalActor actor, PageQuery page);

    PageResult<ClaimSummary> findFinanceQueue(ApprovalActor actor, PageQuery page);

    ClaimDetail getDetail(ApprovalActor actor, ClaimId id);
}
