package io.huahill.jfoundry.demo.expenseapproval.application.claim.query.port.out;

import java.util.Optional;

import io.huahill.jfoundry.demo.expenseapproval.application.claim.query.view.ClaimViews.ClaimDetail;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.query.view.ClaimViews.ClaimSummary;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.query.view.ClaimViews.PageQuery;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.query.view.ClaimViews.PageResult;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ClaimState;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseClaimId;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.UserId;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

@SecondaryPort
public interface ExpenseClaimViewPort {

    PageResult<ClaimSummary> findOwned(UserId claimant, ClaimState state, PageQuery page);

    PageResult<ClaimSummary> findPendingManager(PageQuery page);

    PageResult<ClaimSummary> findPendingFinance(PageQuery page);

    Optional<ClaimDetail> findDetail(ExpenseClaimId id);
}
