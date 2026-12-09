package tn.univ.payment_microservice.cqrs;

import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.modelling.command.AggregateLifecycle;
import org.axonframework.spring.stereotype.Aggregate;

import java.time.Instant;

/** AGRÉGAT : contient la logique métier de l'écriture. Il vérifie la commande, puis publie un événement. */
@Aggregate
public class PaymentAggregate {

    @AggregateIdentifier
    private String paymentId;
    private Long skierId;
    private Long subscriptionId;
    private double amount;
    private String method;

    public PaymentAggregate() {
        // Constructeur sans argument requis par Axon
    }

    @CommandHandler
    public PaymentAggregate(RecordPaymentCommand command) {
        // Règles métier : on refuse avant de publier un événement
        if (command.amount() <= 0) {
            throw new IllegalArgumentException("Le montant doit être positif");
        }
        if (command.skierId() == null || command.subscriptionId() == null) {
            throw new IllegalArgumentException("skierId et subscriptionId sont obligatoires");
        }
        if (command.method() == null || command.method().isBlank()) {
            throw new IllegalArgumentException("Le mode de paiement est obligatoire");
        }
        AggregateLifecycle.apply(new PaymentRecordedEvent(
                command.paymentId(), command.skierId(), command.subscriptionId(),
                command.amount(), command.method(), Instant.now().toString()));
    }

    // L'état de l'agrégat est reconstruit à partir des événements
    @EventSourcingHandler
    public void on(PaymentRecordedEvent event) {
        this.paymentId = event.paymentId();
        this.skierId = event.skierId();
        this.subscriptionId = event.subscriptionId();
        this.amount = event.amount();
        this.method = event.method();
    }
}
