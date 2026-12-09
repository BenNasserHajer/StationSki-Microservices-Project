package tn.univ.payment_microservice.clients;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import java.util.List;
import java.util.Map;

@FeignClient(name = "skier-microservice", contextId = "subscriptionClient")
public interface SubscriptionClient {
    @GetMapping("/subscription/get/{id}")
    SubscriptionDto getSubscription(@PathVariable("id") Long id);
}
