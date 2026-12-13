package tn.univ.payment_microservice.cqrs;

import com.fasterxml.jackson.annotation.JsonProperty;

/** REQUÊTE (lecture) : les paiements d'un skieur. */
public record GetPaymentsBySkierQuery(@JsonProperty("skierId") Long skierId) {
}