package tn.univ.payment_microservice.cqrs;

/** REQUÊTE (lecture) : un paiement par son identifiant. */
public record GetPaymentByIdQuery(String paymentId) {
}
