package tn.univ.skier_microservice.clients;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import java.util.List;
import java.util.Map;

@FeignClient(name = "payment-microservice", contextId = "paymentClient")
public interface PaymentClient {
    @GetMapping("/payments/skier/{skierId}")
    List<Map<String, Object>> bySkier(@PathVariable("skierId") Long skierId);

    @GetMapping("/payments/subscription/{subscriptionId}")
    List<Map<String, Object>> bySubscription(@PathVariable("subscriptionId") Long subscriptionId);
}
