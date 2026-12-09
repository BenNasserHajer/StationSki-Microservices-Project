package tn.univ.skier_microservice.clients;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import java.util.List;
import java.util.Map;

@FeignClient(name = "registration-microservice", contextId = "registrationClient")
public interface RegistrationClient {
    @GetMapping("/registration/skier/{skierId}")
    List<Map<String, Object>> bySkier(@PathVariable("skierId") Long skierId);
}
