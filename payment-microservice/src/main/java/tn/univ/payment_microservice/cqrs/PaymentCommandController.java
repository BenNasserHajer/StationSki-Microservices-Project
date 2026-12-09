package tn.univ.payment_microservice.cqrs;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import tn.univ.payment_microservice.services.BusinessException;

import java.util.Map;
import java.util.UUID;

/** Côté ÉCRITURE : reçoit une requête REST et envoie une commande à Axon. */
@RestController
@RequestMapping("/payments/cqrs")   // commence par /payments pour passer par la route de la gateway
@RequiredArgsConstructor
public class PaymentCommandController {

    private final CommandGateway commandGateway;

    public record PaymentRequest(
            @NotNull Long skierId,
            @NotNull Long subscriptionId,
            @Positive double amount,
            @NotBlank String method) { }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, String> record(@Valid @RequestBody PaymentRequest request) {
        String id = UUID.randomUUID().toString();
        try {
            commandGateway.sendAndWait(new RecordPaymentCommand(
                    id, request.skierId(), request.subscriptionId(), request.amount(), request.method()));
        } catch (Exception e) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Commande refusée : " + e.getMessage());
        }
        return Map.of("paymentId", id);
    }
}
