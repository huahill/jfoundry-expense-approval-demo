package io.huahill.jfoundry.demo.expenseapproval.adapter.in.web.claim;

import java.net.URI;

import io.huahill.jfoundry.demo.expenseapproval.application.identity.port.in.ApprovalActor;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.AddExpenseItemCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.ApproveExpenseClaimByFinanceCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.ApproveExpenseClaimByManagerCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.CreateExpenseClaimCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.RejectExpenseClaimCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.RemoveExpenseItemCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.ReopenExpenseClaimCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.SubmitExpenseClaimCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.UpdateExpenseItemCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.WithdrawExpenseClaimCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.AddExpenseItemUseCase;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.ApproveExpenseClaimByFinanceUseCase;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.ApproveExpenseClaimByManagerUseCase;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.CreateExpenseClaimUseCase;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.RejectExpenseClaimUseCase;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.RemoveExpenseItemUseCase;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.ReopenExpenseClaimUseCase;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.SubmitExpenseClaimUseCase;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.UpdateExpenseItemUseCase;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.WithdrawExpenseClaimUseCase;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.view.ClaimId;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.port.in.ItemId;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.query.view.ClaimViews.PageQuery;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.query.port.in.ExpenseClaimQueryUseCase;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.query.view.ClaimViews.ClaimState;
import io.huahill.jfoundry.demo.expenseapproval.adapter.in.web.claim.request.ClaimRequests.CreateClaimRequest;
import io.huahill.jfoundry.demo.expenseapproval.adapter.in.web.claim.request.ClaimRequests.ExpenseItemRequest;
import io.huahill.jfoundry.demo.expenseapproval.adapter.in.web.claim.request.ClaimRequests.RejectClaimRequest;
import io.huahill.jfoundry.demo.expenseapproval.adapter.in.web.claim.response.ClaimResponses;
import io.huahill.jfoundry.demo.expenseapproval.adapter.in.web.claim.response.ClaimResponses.DetailResponse;
import io.huahill.jfoundry.demo.expenseapproval.adapter.in.web.claim.response.ClaimResponses.PageResponse;
import io.huahill.jfoundry.demo.expenseapproval.adapter.in.web.claim.response.ClaimResponses.SummaryResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@PrimaryAdapter
@RestController
@RequestMapping("/api/claims")
public class ExpenseClaimController {

    private final CreateExpenseClaimUseCase createExpenseClaim;
    private final AddExpenseItemUseCase addExpenseItem;
    private final UpdateExpenseItemUseCase updateExpenseItem;
    private final RemoveExpenseItemUseCase removeExpenseItem;
    private final SubmitExpenseClaimUseCase submitExpenseClaim;
    private final WithdrawExpenseClaimUseCase withdrawExpenseClaim;
    private final ReopenExpenseClaimUseCase reopenExpenseClaim;
    private final ApproveExpenseClaimByManagerUseCase approveExpenseClaimByManager;
    private final ApproveExpenseClaimByFinanceUseCase approveExpenseClaimByFinance;
    private final RejectExpenseClaimUseCase rejectExpenseClaim;
    private final ExpenseClaimQueryUseCase expenseClaimQueries;
    private final RequestActorResolver actorResolver;

    public ExpenseClaimController(
            CreateExpenseClaimUseCase createExpenseClaim,
            AddExpenseItemUseCase addExpenseItem,
            UpdateExpenseItemUseCase updateExpenseItem,
            RemoveExpenseItemUseCase removeExpenseItem,
            SubmitExpenseClaimUseCase submitExpenseClaim,
            WithdrawExpenseClaimUseCase withdrawExpenseClaim,
            ReopenExpenseClaimUseCase reopenExpenseClaim,
            ApproveExpenseClaimByManagerUseCase approveExpenseClaimByManager,
            ApproveExpenseClaimByFinanceUseCase approveExpenseClaimByFinance,
            RejectExpenseClaimUseCase rejectExpenseClaim,
            ExpenseClaimQueryUseCase expenseClaimQueries,
            RequestActorResolver actorResolver) {
        this.createExpenseClaim = createExpenseClaim;
        this.addExpenseItem = addExpenseItem;
        this.updateExpenseItem = updateExpenseItem;
        this.removeExpenseItem = removeExpenseItem;
        this.submitExpenseClaim = submitExpenseClaim;
        this.withdrawExpenseClaim = withdrawExpenseClaim;
        this.reopenExpenseClaim = reopenExpenseClaim;
        this.approveExpenseClaimByManager = approveExpenseClaimByManager;
        this.approveExpenseClaimByFinance = approveExpenseClaimByFinance;
        this.rejectExpenseClaim = rejectExpenseClaim;
        this.expenseClaimQueries = expenseClaimQueries;
        this.actorResolver = actorResolver;
    }

    @PostMapping
    public ResponseEntity<Void> create(
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader("X-User-Role") String role,
            @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 128) String idempotencyKey,
            @Valid @RequestBody CreateClaimRequest request) {
        ClaimId id = createExpenseClaim.create(
                new CreateExpenseClaimCommand(actor(userId, role), request.title(), idempotencyKey));
        return ResponseEntity.created(URI.create("/api/claims/" + id.value())).build();
    }

    @PostMapping("/{claimId}/items")
    public ResponseEntity<Void> addItem(
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader("X-User-Role") String role,
            @PathVariable String claimId,
            @Valid @RequestBody ExpenseItemRequest request) {
        addExpenseItem.addItem(new AddExpenseItemCommand(
                actor(userId, role), ClaimId.of(claimId),
                request.expenseDate(), request.category(), request.amount(),
                request.description(), request.receiptReference()));
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{claimId}/items/{itemId}")
    public ResponseEntity<Void> updateItem(
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader("X-User-Role") String role,
            @PathVariable String claimId,
            @PathVariable String itemId,
            @Valid @RequestBody ExpenseItemRequest request) {
        updateExpenseItem.updateItem(new UpdateExpenseItemCommand(
                actor(userId, role), ClaimId.of(claimId), ItemId.of(itemId),
                request.expenseDate(), request.category(), request.amount(),
                request.description(), request.receiptReference()));
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{claimId}/items/{itemId}")
    public ResponseEntity<Void> removeItem(
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader("X-User-Role") String role,
            @PathVariable String claimId,
            @PathVariable String itemId) {
        removeExpenseItem.removeItem(new RemoveExpenseItemCommand(
                actor(userId, role), ClaimId.of(claimId), ItemId.of(itemId)));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{claimId}/submit")
    public ResponseEntity<Void> submit(
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader("X-User-Role") String role,
            @PathVariable String claimId) {
        submitExpenseClaim.submit(new SubmitExpenseClaimCommand(
                actor(userId, role), ClaimId.of(claimId)));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{claimId}/withdraw")
    public ResponseEntity<Void> withdraw(
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader("X-User-Role") String role,
            @PathVariable String claimId) {
        withdrawExpenseClaim.withdraw(new WithdrawExpenseClaimCommand(
                actor(userId, role), ClaimId.of(claimId)));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{claimId}/reopen")
    public ResponseEntity<Void> reopen(
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader("X-User-Role") String role,
            @PathVariable String claimId) {
        reopenExpenseClaim.reopen(new ReopenExpenseClaimCommand(
                actor(userId, role), ClaimId.of(claimId)));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{claimId}/manager-approval")
    public ResponseEntity<Void> approveByManager(
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader("X-User-Role") String role,
            @PathVariable String claimId) {
        approveExpenseClaimByManager.approveByManager(new ApproveExpenseClaimByManagerCommand(
                actor(userId, role), ClaimId.of(claimId)));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{claimId}/finance-approval")
    public ResponseEntity<Void> approveByFinance(
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader("X-User-Role") String role,
            @PathVariable String claimId) {
        approveExpenseClaimByFinance.approveByFinance(new ApproveExpenseClaimByFinanceCommand(
                actor(userId, role), ClaimId.of(claimId)));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{claimId}/rejection")
    public ResponseEntity<Void> reject(
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader("X-User-Role") String role,
            @PathVariable String claimId,
            @Valid @RequestBody RejectClaimRequest request) {
        rejectExpenseClaim.reject(new RejectExpenseClaimCommand(
                actor(userId, role), ClaimId.of(claimId), request.reason()));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/mine")
    public PageResponse<SummaryResponse> findMine(
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader("X-User-Role") String role,
            @RequestParam(required = false) ClaimState state,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ClaimResponses.from(expenseClaimQueries.findMine(
                actor(userId, role), state, new PageQuery(page, size)));
    }

    @GetMapping("/manager-queue")
    public PageResponse<SummaryResponse> findManagerQueue(
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader("X-User-Role") String role,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ClaimResponses.from(expenseClaimQueries.findManagerQueue(
                actor(userId, role), new PageQuery(page, size)));
    }

    @GetMapping("/finance-queue")
    public PageResponse<SummaryResponse> findFinanceQueue(
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader("X-User-Role") String role,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ClaimResponses.from(expenseClaimQueries.findFinanceQueue(
                actor(userId, role), new PageQuery(page, size)));
    }

    @GetMapping("/{claimId}")
    public DetailResponse getDetail(
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader("X-User-Role") String role,
            @PathVariable String claimId) {
        return ClaimResponses.from(expenseClaimQueries.getDetail(
                actor(userId, role), ClaimId.of(claimId)));
    }

    private ApprovalActor actor(String userId, String role) {
        return actorResolver.resolve(userId, role);
    }

}
