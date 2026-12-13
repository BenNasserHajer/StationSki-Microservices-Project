package tn.univ.payment_microservice.controllers;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import tn.univ.payment_microservice.dto.*;
import tn.univ.payment_microservice.entities.*;
import tn.univ.payment_microservice.services.*;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ControllerDelegationTest {
    @Mock private IPaymentServices service;
    @Mock private HttpServletRequest request;
    @InjectMocks private PaymentRestController controller;
    @InjectMocks private ApiExceptionHandler exceptionHandler;

    @Test
    void shouldDelegatePaymentAndRefundEndpoints() {
        Payment payment = new Payment();
        Refund refund = new Refund();
        PaymentReceipt receipt = new PaymentReceipt("r", 1L, 2L, "Amina Test", 3L, null, null,
                PaymentMethod.CARD, PaymentStatus.PENDING, BigDecimal.TEN, BigDecimal.ZERO,
                BigDecimal.ZERO, List.of());
        when(service.record(any(Requests.PaymentInput.class))).thenReturn(payment);
        when(service.get(1L)).thenReturn(payment);
        when(service.bySkier(2L)).thenReturn(List.of(payment));
        when(service.bySubscription(3L)).thenReturn(List.of(payment));
        when(service.changeStatus(eq(1L), any(Requests.PaymentState.class))).thenReturn(payment);
        when(service.refund(eq(1L), any(Requests.RefundInput.class))).thenReturn(refund);
        when(service.refunds(1L)).thenReturn(List.of(refund));
        when(service.receipt(1L)).thenReturn(receipt);

        Requests.PaymentInput input = new Requests.PaymentInput();
        input.setSkierId(2L);
        input.setSubscriptionId(3L);
        input.setAmount(BigDecimal.TEN);
        input.setMethod(PaymentMethod.CARD);
        Requests.PaymentState state = new Requests.PaymentState();
        state.setStatus(PaymentStatus.PAID);
        Requests.RefundInput refundInput = new Requests.RefundInput();
        refundInput.setAmount(BigDecimal.ONE);
        refundInput.setReason("Correction");

        assertSame(payment, controller.record(input));
        assertSame(payment, controller.get(1L));
        assertEquals(List.of(payment), controller.bySkier(2L));
        assertEquals(List.of(payment), controller.bySubscription(3L));
        assertSame(payment, controller.status(1L, state));
        assertSame(refund, controller.refund(1L, refundInput));
        assertEquals(List.of(refund), controller.refunds(1L));
        assertSame(receipt, controller.receipt(1L));

        ArgumentCaptor<Requests.PaymentInput> captor = ArgumentCaptor.forClass(Requests.PaymentInput.class);
        verify(service).record(captor.capture());
        assertEquals(2L, captor.getValue().getSkierId());
        assertEquals(BigDecimal.TEN, captor.getValue().getAmount());
    }

    @Test
    void shouldMapBusinessInvalidConflictAndDatabaseExceptions() {
        when(request.getRequestURI()).thenReturn("/payments/test");
        var business = exceptionHandler.business(new BusinessException(HttpStatus.NOT_FOUND, "missing"), request);
        assertEquals(HttpStatus.NOT_FOUND, business.getStatusCode());
        assertEquals("missing", business.getBody().getMessage());
        assertEquals("/payments/test", business.getBody().getPath());
        assertNotNull(business.getBody().getTimestamp());

        var invalid = exceptionHandler.invalid(new IllegalArgumentException(), request);
        assertEquals(HttpStatus.BAD_REQUEST, invalid.getStatusCode());
        var conflict = exceptionHandler.conflict(new DataIntegrityViolationException("duplicate"), request);
        assertEquals(HttpStatus.CONFLICT, conflict.getStatusCode());
        var unavailable = exceptionHandler.databaseUnavailable(
                new org.springframework.transaction.CannotCreateTransactionException("offline"), request);
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, unavailable.getStatusCode());
    }
}
