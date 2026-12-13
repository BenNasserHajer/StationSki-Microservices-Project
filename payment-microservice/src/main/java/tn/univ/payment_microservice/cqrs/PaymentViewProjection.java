package tn.univ.payment_microservice.cqrs;

import lombok.RequiredArgsConstructor;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.stereotype.Component;

import java.util.NoSuchElementException;

/** PROJECTEUR : écoute les événements pour remplir la table de lecture, et répond aux requêtes. */
@Component
@RequiredArgsConstructor
@ProcessingGroup("payment-view")
public class PaymentViewProjection {

    private final PaymentViewRepository repository;

    // Côté événements : à chaque PaymentRecordedEvent, on ajoute une ligne dans payment_view
    @EventHandler
    public void on(PaymentRecordedEvent event) {
        PaymentView view = new PaymentView();
        view.setPaymentId(event.paymentId());
        view.setSkierId(event.skierId());
        view.setSubscriptionId(event.subscriptionId());
        view.setAmount(event.amount());
        view.setMethod(event.method());
        view.setRecordedAt(event.recordedAt());
        repository.save(view);
    }

    // Côté requêtes
    @QueryHandler
    public PaymentView handle(GetPaymentByIdQuery query) {
        return repository.findById(query.paymentId())
                .orElseThrow(() -> new NoSuchElementException("Paiement introuvable"));
    }

    @QueryHandler
    public PaymentViewList handle(GetPaymentsBySkierQuery query) {
        return new PaymentViewList(repository.findBySkierId(query.skierId()));
    }
}