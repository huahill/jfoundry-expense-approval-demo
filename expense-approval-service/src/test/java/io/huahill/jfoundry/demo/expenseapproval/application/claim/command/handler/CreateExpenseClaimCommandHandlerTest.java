package io.huahill.jfoundry.demo.expenseapproval.application.claim.command.handler;

import java.lang.reflect.Method;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import io.huahill.jfoundry.demo.expenseapproval.application.identity.port.in.ApprovalActor;
import io.huahill.jfoundry.demo.expenseapproval.application.identity.port.in.ApprovalRole;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.CreateExpenseClaimCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.port.in.ClaimId;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ClaimState;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseClaim;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseClaimId;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.UserId;
import io.huahill.jfoundry.demo.expenseapproval.domain.repository.ExpenseClaimRepository;
import io.huahill.jfoundry.application.transaction.TransactionCallback;
import io.huahill.jfoundry.application.transaction.TransactionOptions;
import io.huahill.jfoundry.application.transaction.TransactionRunner;
import org.jmolecules.architecture.cqrs.Command;
import org.jmolecules.architecture.cqrs.CommandHandler;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class CreateExpenseClaimCommandHandlerTest {

    private static final Instant NOW = Instant.parse("2026-07-12T08:00:00Z");

    @Mock
    private ExpenseClaimRepository repository;

    @Test
    void commandAndHandlerExpressCqrsAndTransactionBoundary() throws Exception {
        assertThat(CreateExpenseClaimCommand.class).hasAnnotation(Command.class);
        Method create = CreateExpenseClaimCommandHandler.class
                .getDeclaredMethod("create", CreateExpenseClaimCommand.class);
        assertThat(create.isAnnotationPresent(CommandHandler.class)).isTrue();
    }

    @Test
    void createsAndSavesDraftOwnedByEmployeeInsideAnExplicitTransaction() {
        RecordingTransactionRunner transactions = new RecordingTransactionRunner();
        CreateExpenseClaimCommandHandler handler = new CreateExpenseClaimCommandHandler(
                repository, Clock.fixed(NOW, ZoneOffset.UTC), transactions);
        ApprovalActor employee = new ApprovalActor("employee-1", ApprovalRole.EMPLOYEE);

        ClaimId id = handler.create(new CreateExpenseClaimCommand(employee, "Customer visit"));

        ArgumentCaptor<ExpenseClaim> captor = ArgumentCaptor.forClass(ExpenseClaim.class);
        verify(repository).add(captor.capture());
        assertThat(captor.getValue().id()).isEqualTo(ExpenseClaimId.of(id.value()));
        assertThat(captor.getValue().claimant()).isEqualTo(UserId.of(employee.userId()));
        assertThat(captor.getValue().state()).isEqualTo(ClaimState.DRAFT);
        assertThat(transactions.calls).isEqualTo(1);
    }

    private static final class RecordingTransactionRunner implements TransactionRunner {

        private int calls;

        @Override
        public <T> T call(TransactionOptions options, TransactionCallback<T> callback) {
            calls++;
            return callback.execute();
        }
    }
}
