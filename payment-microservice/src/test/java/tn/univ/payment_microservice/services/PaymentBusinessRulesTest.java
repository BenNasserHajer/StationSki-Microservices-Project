package tn.univ.payment_microservice.services;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import tn.univ.payment_microservice.clients.ResilientSkierClient;
import tn.univ.payment_microservice.clients.ResilientSubscriptionClient;
import tn.univ.payment_microservice.clients.SkierDto;
import tn.univ.payment_microservice.clients.SubscriptionDto;
import tn.univ.payment_microservice.dto.PaymentReceipt;
import tn.univ.payment_microservice.dto.Requests;
import tn.univ.payment_microservice.entities.*;
import tn.univ.payment_microservice.repositories.PaymentRepository;
import tn.univ.payment_microservice.repositories.RefundRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Règles métier des paiements, sans Spring, sans base de données et sans les autres microservices. */
class PaymentBusinessRulesTest {

    private final PaymentRepository payments = mock(PaymentRepository.class);
    private final RefundRepository refunds = mock(RefundRepository.class);
    private final ResilientSkierClient skierClient = mock(ResilientSkierClient.class);
    private final ResilientSubscriptionClient subscriptionClient = mock(ResilientSubscriptionClient.class);
    private final PaymentServicesImpl service = new PaymentServicesImpl(payments, refunds, skierClient, subscriptionClient);

    @Test
    void paidPaymentCannotBecomeFailed() {
        Payment p = new Payment();
        p.setStatus(PaymentStatus.PAID);
        when(payments.lockById(1L)).thenReturn(Optional.of(p));
        Requests.PaymentState input = new Requests.PaymentState();
        input.setStatus(PaymentStatus.FAILED);

        assertEquals(HttpStatus.CONFLICT, assertThrows(BusinessException.class, () -> service.changeStatus(1L, input)).getStatus());
        assertEquals(PaymentStatus.PAID, p.getStatus());
    }

    @Test
    void pendingPaymentCanBecomePaid() {
        Payment p = new Payment();
        p.setStatus(PaymentStatus.PENDING);
        when(payments.lockById(1L)).thenReturn(Optional.of(p));
        Requests.PaymentState input = new Requests.PaymentState();
        input.setStatus(PaymentStatus.PAID);

        assertEquals(PaymentStatus.PAID, service.changeStatus(1L, input).getStatus());
        assertNotNull(p.getPaidAt());
    }

    @Test
    void refundCannotExceedRemainingPaidAmount() {
        Payment p = new Payment();
        p.setStatus(PaymentStatus.PARTIALLY_REFUNDED);
        p.setAmount(new BigDecimal("100.00"));
        p.setRefundedAmount(new BigDecimal("75.00"));
        when(payments.lockById(1L)).thenReturn(Optional.of(p));
        Requests.RefundInput input = new Requests.RefundInput();
        input.setAmount(new BigDecimal("25.01"));
        input.setReason("Correction");

        assertEquals(HttpStatus.CONFLICT, assertThrows(BusinessException.class, () -> service.refund(1L, input)).getStatus());
        verify(refunds, never()).save(any(Refund.class));
    }

    @Test
    void fullRefundMarksPaymentRefunded() {
        Payment p = new Payment();
        p.setStatus(PaymentStatus.PAID);
        p.setAmount(new BigDecimal("100.00"));
        p.setRefundedAmount(BigDecimal.ZERO);
        when(payments.lockById(1L)).thenReturn(Optional.of(p));
        when(refunds.save(any(Refund.class))).thenAnswer(i -> i.getArgument(0));
        Requests.RefundInput input = new Requests.RefundInput();
        input.setAmount(new BigDecimal("100.00"));
        input.setReason("Annulation");

        service.refund(1L, input);

        assertEquals(PaymentStatus.REFUNDED, p.getStatus());
    }

    @Test
    void recordRejectsSubscriptionNotAssignedToSkier() {
        SubscriptionDto assigned = new SubscriptionDto(9L, LocalDate.now(), LocalDate.now().plusMonths(1), 50f, "MONTHLY");
        SubscriptionDto requested = new SubscriptionDto(2L, LocalDate.now(), LocalDate.now().plusMonths(1), 50f, "MONTHLY");
        when(skierClient.getSkier(1L)).thenReturn(new SkierDto(1L, "Amina", "Test", LocalDate.of(2000, 1, 1), "Tunis", assigned));
        when(subscriptionClient.getSubscription(2L)).thenReturn(requested);
        Requests.PaymentInput input = new Requests.PaymentInput();
        input.setSkierId(1L);
        input.setSubscriptionId(2L);
        input.setAmount(new BigDecimal("10.00"));
        input.setMethod(PaymentMethod.CARD);

        assertEquals(HttpStatus.CONFLICT, assertThrows(BusinessException.class, () -> service.record(input)).getStatus());
        verify(payments, never()).save(any(Payment.class));
    }

    @Test
    void recordRejectsNegativeOrZeroAmount() {
        Requests.PaymentInput input = new Requests.PaymentInput();
        input.setSkierId(1L);
        input.setSubscriptionId(2L);
        input.setAmount(BigDecimal.ZERO);
        input.setMethod(PaymentMethod.CARD);

        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(BusinessException.class, () -> service.record(input)).getStatus());
        verifyNoInteractions(skierClient, subscriptionClient);
    }

    @Test
    void receiptContainsNetAmountAndSkierName() {
        SkierDto skier = new SkierDto(2L, "Amina", "Test", LocalDate.of(2000, 1, 1), "Tunis", null);
        when(skierClient.getSkier(2L)).thenReturn(skier);
        Payment p = new Payment();
        p.setId(1L);
        p.setSkierId(2L);
        p.setSubscriptionId(3L);
        p.setReceiptNumber("SKI-TEST");
        p.setAmount(new BigDecimal("100.00"));
        p.setRefundedAmount(new BigDecimal("25.00"));
        p.setStatus(PaymentStatus.PARTIALLY_REFUNDED);
        p.setPaidAt(LocalDateTime.of(2026, 1, 15, 10, 0));
        Refund r = new Refund();
        r.setAmount(new BigDecimal("25.00"));
        when(payments.findById(1L)).thenReturn(Optional.of(p));
        when(refunds.findByPayment_Id(1L)).thenReturn(Collections.singletonList(r));

        PaymentReceipt receipt = service.receipt(1L);

        assertEquals("SKI-TEST", receipt.getReceiptNumber());
        assertEquals("Amina Test", receipt.getSkierName());
        assertEquals(new BigDecimal("75.00"), receipt.getNetAmount());
        assertEquals(Collections.singletonList(r), receipt.getRefunds());
    }
}
