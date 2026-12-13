package tn.univ.payment_microservice.cqrs;

import com.fasterxml.jackson.annotation.JsonProperty;

/** REQUÊTE (lecture) : un paiement par son identifiant. */
public record GetPaymentByIdQuery(@JsonProperty("paymentId") String paymentId) {
}