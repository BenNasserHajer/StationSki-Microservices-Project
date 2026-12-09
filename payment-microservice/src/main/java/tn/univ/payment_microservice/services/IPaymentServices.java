package tn.univ.payment_microservice.services;

import tn.univ.payment_microservice.dto.PaymentReceipt;
import tn.univ.payment_microservice.dto.Requests;
import tn.univ.payment_microservice.entities.Payment;
import tn.univ.payment_microservice.entities.Refund;

import java.util.List;

public interface IPaymentServices {
    Payment record(Requests.PaymentInput input);

    Payment get(Long id);

    Payment changeStatus(Long id, Requests.PaymentState input);

    Refund refund(Long id, Requests.RefundInput input);

    List<Payment> bySkier(Long skierId);

    List<Payment> bySubscription(Long subscriptionId);

    List<Refund> refunds(Long paymentId);

    PaymentReceipt receipt(Long paymentId);
}
