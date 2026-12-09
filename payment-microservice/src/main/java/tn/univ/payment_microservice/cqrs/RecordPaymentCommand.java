package tn.univ.payment_microservice.cqrs;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

/** COMMANDE (écriture) : "enregistrer un paiement". Elle exprime une intention, elle ne change rien toute seule. */
public record RecordPaymentCommand(
        @TargetAggregateIdentifier String paymentId,   // identifie l'agrégat visé par la commande
        Long skierId,
        Long subscriptionId,
        double amount,
        String method) {
}
