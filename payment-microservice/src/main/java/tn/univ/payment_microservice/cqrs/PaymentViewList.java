package tn.univ.payment_microservice.cqrs;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/** Réponse de la requête "paiements d'un skieur" (la liste est emballée pour que Jackson la reconstruise correctement). */
public record PaymentViewList(@JsonProperty("payments") List<PaymentView> payments) {
}