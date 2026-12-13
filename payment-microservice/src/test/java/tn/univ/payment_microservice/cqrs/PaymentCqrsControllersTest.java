package tn.univ.payment_microservice.cqrs;

import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.QueryGateway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import tn.univ.payment_microservice.services.BusinessException;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentCqrsControllersTest {
    @Mock private CommandGateway commandGateway;
    @Mock private QueryGateway queryGateway;
    @InjectMocks private PaymentCommandController commandController;
    @InjectMocks private PaymentQueryController queryController;

    @Test
    void shouldSendRecordCommandAndReturnGeneratedId() {
        PaymentCommandController.PaymentRequest input =
                new PaymentCommandController.PaymentRequest(1L, 2L, 20.5, "CARD");
        when(commandGateway.sendAndWait(any(RecordPaymentCommand.class))).thenReturn(null);

        var response = commandController.record(input);

        assertNotNull(response.get("paymentId"));
        ArgumentCaptor<RecordPaymentCommand> command = ArgumentCaptor.forClass(RecordPaymentCommand.class);
        verify(commandGateway).sendAndWait(command.capture());
        assertEquals(response.get("paymentId"), command.getValue().paymentId());
        assertEquals(1L, command.getValue().skierId());
        assertEquals(2L, command.getValue().subscriptionId());
        assertEquals(20.5, command.getValue().amount());
        assertEquals("CARD", command.getValue().method());
    }

    @Test
    void shouldConvertRejectedCommandToBadRequest() {
        when(commandGateway.sendAndWait(any(RecordPaymentCommand.class)))
                .thenThrow(new IllegalArgumentException("invalid"));
        PaymentCommandController.PaymentRequest input =
                new PaymentCommandController.PaymentRequest(1L, 2L, 20.5, "CARD");

        BusinessException error = assertThrows(BusinessException.class, () -> commandController.record(input));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
        assertTrue(error.getMessage().contains("invalid"));
    }

    @Test
    void shouldAnswerPaymentQueriesAndTranslateMissingPayment() {
        PaymentView expected = new PaymentView();
        doReturn(CompletableFuture.completedFuture(expected)).when(queryGateway)
                .query(any(GetPaymentByIdQuery.class), any(ResponseType.class));
        assertSame(expected, queryController.byId("p-1"));

        List<PaymentView> views = List.of(expected);
doReturn(CompletableFuture.completedFuture(new PaymentViewList(views))).when(queryGateway)
        .query(any(GetPaymentsBySkierQuery.class), any(ResponseType.class));
assertSame(views, queryController.bySkier(1L));

        doReturn(CompletableFuture.failedFuture(new NoSuchElementException("missing"))).when(queryGateway)
                .query(any(GetPaymentByIdQuery.class), any(ResponseType.class));
        assertEquals(HttpStatus.NOT_FOUND,
                assertThrows(BusinessException.class, () -> queryController.byId("missing")).getStatus());
    }

    @Test
    void shouldValidateAggregateCommandsAndApplyRecordedEventState() {
        assertThrows(IllegalArgumentException.class, () -> new PaymentAggregate(
                new RecordPaymentCommand("p", 1L, 2L, 0, "CARD")));
        assertThrows(IllegalArgumentException.class, () -> new PaymentAggregate(
                new RecordPaymentCommand("p", null, 2L, 1, "CARD")));
        assertThrows(IllegalArgumentException.class, () -> new PaymentAggregate(
                new RecordPaymentCommand("p", 1L, 2L, 1, " ")));

        PaymentAggregate aggregate = new PaymentAggregate();
        aggregate.on(new PaymentRecordedEvent("p-1", 1L, 2L, 42.5, "CARD", "now"));
        assertEquals("p-1", ReflectionTestUtils.getField(aggregate, "paymentId"));
        assertEquals(1L, ReflectionTestUtils.getField(aggregate, "skierId"));
        assertEquals(2L, ReflectionTestUtils.getField(aggregate, "subscriptionId"));
        assertEquals(42.5, ReflectionTestUtils.getField(aggregate, "amount"));
        assertEquals("CARD", ReflectionTestUtils.getField(aggregate, "method"));
    }
}
