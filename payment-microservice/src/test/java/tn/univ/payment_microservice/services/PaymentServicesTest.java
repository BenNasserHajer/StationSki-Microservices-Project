package tn.univ.payment_microservice.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import tn.univ.payment_microservice.clients.*;
import tn.univ.payment_microservice.dto.PaymentReceipt;
import tn.univ.payment_microservice.dto.Requests;
import tn.univ.payment_microservice.entities.*;
import tn.univ.payment_microservice.repositories.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentServicesTest {
    @Mock private PaymentRepository payments;
    @Mock private RefundRepository refunds;
    @Mock private ResilientSkierClient skierClient;
    @Mock private ResilientSubscriptionClient subscriptionClient;
    @InjectMocks private PaymentServicesImpl service;

    @Test
    void shouldRecordPaymentAndRejectDuplicateReference() {
        Requests.PaymentInput input = paymentInput();
        when(skierClient.getSkier(1L)).thenReturn(skierWithSubscription());
        when(subscriptionClient.getSubscription(2L)).thenReturn(subscriptionDto());
        when(payments.existsByTransactionReference("tx-1")).thenReturn(false);
        when(payments.save(any(Payment.class))).thenAnswer(invocation -> {
            Payment saved = invocation.getArgument(0);
            saved.setId(7L);
            return saved;
        });

        Payment result = service.record(input);
        assertEquals(7L, result.getId());
        assertEquals(PaymentStatus.PENDING, result.getStatus());
        assertEquals(new BigDecimal("25.00"), result.getAmount());
        assertNotNull(result.getReceiptNumber());

        when(payments.existsByTransactionReference("tx-1")).thenReturn(true);
        assertEquals(HttpStatus.CONFLICT, assertThrows(BusinessException.class,
                () -> service.record(input)).getStatus());
    }

    @Test
    void shouldRetrievePaymentAndRejectInvalidOrMissingId() {
        Payment payment = payment(1L, PaymentStatus.PENDING);
        when(payments.findById(1L)).thenReturn(Optional.of(payment));
        assertSame(payment, service.get(1L));
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(BusinessException.class, () -> service.get(0L)).getStatus());
        when(payments.findById(2L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND,
                assertThrows(BusinessException.class, () -> service.get(2L)).getStatus());
    }

    @Test
    void shouldAllowUnchangedOrFailedPendingStatusAndRejectInvalidTransitions() {
        Payment pending = payment(1L, PaymentStatus.PENDING);
        when(payments.lockById(1L)).thenReturn(Optional.of(pending));
        Requests.PaymentState same = new Requests.PaymentState();
        same.setStatus(PaymentStatus.PENDING);
        assertSame(pending, service.changeStatus(1L, same));

        Requests.PaymentState failed = new Requests.PaymentState();
        failed.setStatus(PaymentStatus.FAILED);
        assertEquals(PaymentStatus.FAILED, service.changeStatus(1L, failed).getStatus());

        Requests.PaymentState missingStatus = new Requests.PaymentState();
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(BusinessException.class,
                () -> service.changeStatus(1L, missingStatus)).getStatus());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(BusinessException.class,
                () -> service.changeStatus(0L, failed)).getStatus());
        when(payments.lockById(2L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(BusinessException.class,
                () -> service.changeStatus(2L, failed)).getStatus());
    }

    @Test
    void shouldPartiallyRefundAndRejectUnpaidPayment() {
        Payment paid = payment(1L, PaymentStatus.PAID);
        when(payments.lockById(1L)).thenReturn(Optional.of(paid));
        when(refunds.save(any(Refund.class))).thenAnswer(invocation -> invocation.getArgument(0));
        Requests.RefundInput input = refundInput("40.00");

        Refund refund = service.refund(1L, input);
        assertEquals(new BigDecimal("40.00"), refund.getAmount());
        assertEquals(new BigDecimal("40.00"), paid.getRefundedAmount());
        assertEquals(PaymentStatus.PARTIALLY_REFUNDED, paid.getStatus());

        Payment pending = payment(2L, PaymentStatus.PENDING);
        when(payments.lockById(2L)).thenReturn(Optional.of(pending));
        assertEquals(HttpStatus.CONFLICT, assertThrows(BusinessException.class,
                () -> service.refund(2L, input)).getStatus());
        verify(refunds, times(1)).save(any(Refund.class));
    }

    @Test
    void shouldListPaymentsAndRefundsAfterValidatingRemoteReferences() {
        Payment payment = payment(1L, PaymentStatus.PAID);
        List<Payment> expectedPayments = List.of(payment);
        List<Refund> expectedRefunds = List.of(new Refund());
        when(skierClient.getSkier(1L)).thenReturn(skierWithSubscription());
        when(subscriptionClient.getSubscription(2L)).thenReturn(subscriptionDto());
        when(payments.findBySkierId(1L)).thenReturn(expectedPayments);
        when(payments.findBySubscriptionId(2L)).thenReturn(expectedPayments);
        when(payments.findById(1L)).thenReturn(Optional.of(payment));
        when(refunds.findByPayment_Id(1L)).thenReturn(expectedRefunds);

        assertSame(expectedPayments, service.bySkier(1L));
        assertSame(expectedPayments, service.bySubscription(2L));
        assertSame(expectedRefunds, service.refunds(1L));
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(BusinessException.class, () -> service.bySkier(0L)).getStatus());
    }

    private static Requests.PaymentInput paymentInput() {
        Requests.PaymentInput input = new Requests.PaymentInput();
        input.setSkierId(1L);
        input.setSubscriptionId(2L);
        input.setAmount(new BigDecimal("25.00"));
        input.setMethod(PaymentMethod.CARD);
        input.setTransactionReference("tx-1");
        return input;
    }

    private static Requests.RefundInput refundInput(String amount) {
        Requests.RefundInput input = new Requests.RefundInput();
        input.setAmount(new BigDecimal(amount));
        input.setReason("Correction");
        return input;
    }

    private static SkierDto skierWithSubscription() {
        return new SkierDto(1L, "Amina", "Test", LocalDate.of(2000, 1, 1), "Tunis", subscriptionDto());
    }

    private static SubscriptionDto subscriptionDto() {
        return new SubscriptionDto(2L, LocalDate.of(2027, 1, 1), LocalDate.of(2027, 2, 1), 50f, "MONTHLY");
    }

    private static Payment payment(Long id, PaymentStatus status) {
        Payment payment = new Payment();
        payment.setId(id);
        payment.setStatus(status);
        payment.setAmount(new BigDecimal("100.00"));
        payment.setRefundedAmount(BigDecimal.ZERO);
        return payment;
    }
}
