package tn.univ.payment_microservice.cqrs;

import lombok.RequiredArgsConstructor;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.web.bind.annotation.*;
import tn.univ.payment_microservice.services.BusinessException;

import java.util.List;
import java.util.concurrent.CompletionException;

/** Côté LECTURE : reçoit une requête REST et envoie une query à Axon. */
@RestController
@RequestMapping("/payments/cqrs")
@RequiredArgsConstructor
public class PaymentQueryController {

    private final QueryGateway queryGateway;

    @GetMapping("/{paymentId}")
    public PaymentView byId(@PathVariable String paymentId) {
        try {
            return queryGateway.query(new GetPaymentByIdQuery(paymentId),
                    ResponseTypes.instanceOf(PaymentView.class)).join();
        } catch (CompletionException e) {
            throw BusinessException.missing("Paiement");
        }
    }

    @GetMapping("/skier/{skierId}")
    public List<PaymentView> bySkier(@PathVariable Long skierId) {
        return queryGateway.query(new GetPaymentsBySkierQuery(skierId),
                ResponseTypes.instanceOf(PaymentViewList.class)).join().payments();
    }
}
