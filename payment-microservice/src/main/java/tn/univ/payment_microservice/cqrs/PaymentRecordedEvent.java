package tn.univ.payment_microservice.cqrs;

/** ÉVÉNEMENT : "un paiement a été enregistré". C'est un fait passé, stocké dans Axon Server. */
public record PaymentRecordedEvent(
        String paymentId,
        Long skierId,
        Long subscriptionId,
        double amount,
        String method,
        String recordedAt) {
}
