package tn.univ.payment_microservice.cqrs;

/** REQUÊTE (lecture) : les paiements d'un skieur. */
public record GetPaymentsBySkierQuery(Long skierId) {
}
