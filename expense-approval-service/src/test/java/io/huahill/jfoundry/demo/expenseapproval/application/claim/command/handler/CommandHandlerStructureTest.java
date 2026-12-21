package io.huahill.jfoundry.demo.expenseapproval.application.claim.command.handler;

import java.lang.reflect.Method;
import java.util.stream.Stream;

import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.AddExpenseItemCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.ApproveExpenseClaimByFinanceCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.ApproveExpenseClaimByManagerCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.RejectExpenseClaimCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.RemoveExpenseItemCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.ReopenExpenseClaimCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.SubmitExpenseClaimCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.UpdateExpenseItemCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.WithdrawExpenseClaimCommand;
import org.jmolecules.architecture.cqrs.Command;
import org.jmolecules.architecture.cqrs.CommandHandler;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import static org.assertj.core.api.Assertions.assertThat;

class CommandHandlerStructureTest {

    @ParameterizedTest
    @MethodSource("handlerCases")
    void eachCommandHasOneBusinessActionHandler(HandlerCase handlerCase) throws Exception {
        assertThat(handlerCase.commandType()).hasAnnotation(Command.class);
        Method action = handlerCase.handlerType()
                .getDeclaredMethod(handlerCase.methodName(), handlerCase.commandType());
        assertThat(action.isAnnotationPresent(CommandHandler.class)).isTrue();
    }

    private static Stream<HandlerCase> handlerCases() {
        return Stream.of(
                new HandlerCase("addItem", AddExpenseItemCommand.class, AddExpenseItemCommandHandler.class),
                new HandlerCase("updateItem", UpdateExpenseItemCommand.class, UpdateExpenseItemCommandHandler.class),
                new HandlerCase("removeItem", RemoveExpenseItemCommand.class, RemoveExpenseItemCommandHandler.class),
                new HandlerCase("submit", SubmitExpenseClaimCommand.class, SubmitExpenseClaimCommandHandler.class),
                new HandlerCase("approveByManager", ApproveExpenseClaimByManagerCommand.class,
                        ApproveExpenseClaimByManagerCommandHandler.class),
                new HandlerCase("approveByFinance", ApproveExpenseClaimByFinanceCommand.class,
                        ApproveExpenseClaimByFinanceCommandHandler.class),
                new HandlerCase("reject", RejectExpenseClaimCommand.class, RejectExpenseClaimCommandHandler.class),
                new HandlerCase("reopen", ReopenExpenseClaimCommand.class, ReopenExpenseClaimCommandHandler.class),
                new HandlerCase("withdraw", WithdrawExpenseClaimCommand.class, WithdrawExpenseClaimCommandHandler.class));
    }

    private record HandlerCase(String methodName, Class<?> commandType, Class<?> handlerType) {
    }
}
