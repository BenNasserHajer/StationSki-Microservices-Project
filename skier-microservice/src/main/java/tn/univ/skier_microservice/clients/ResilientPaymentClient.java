package tn.univ.skier_microservice.clients;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.ratelimiter.RequestNotPermitted;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import tn.univ.skier_microservice.services.BusinessException;

import java.util.List;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class ResilientPaymentClient {

    private final PaymentClient paymentClient;

    @Retry(name = "paymentService", fallbackMethod = "fallback")
    @CircuitBreaker(name = "paymentService")
    @RateLimiter(name = "paymentService")
    public List<Map<String, Object>> bySkier(Long skierId) {
        return paymentClient.bySkier(skierId);
    }

    @Retry(name = "paymentService", fallbackMethod = "fallback")
    @CircuitBreaker(name = "paymentService")
    @RateLimiter(name = "paymentService")
    public List<Map<String, Object>> bySubscription(Long subscriptionId) {
        return paymentClient.bySubscription(subscriptionId);
    }

    private List<Map<String, Object>> fallback(Long id, RequestNotPermitted e) {
        log.warn("Rate limiter: trop d'appels vers payment-microservice");
        throw new BusinessException(HttpStatus.TOO_MANY_REQUESTS, "Trop de requêtes, réessayez dans un instant");
    }

    private List<Map<String, Object>> fallback(Long id, CallNotPermittedException e) {
        log.warn("Circuit breaker ouvert: payment-microservice indisponible");
        throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, "Service paiements indisponible, réessayez plus tard");
    }

    private List<Map<String, Object>> fallback(Long id, Throwable t) {
        log.warn("Appel à payment-microservice échoué après 3 tentatives: {}", t.toString());
        throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, "Service paiements indisponible, réessayez plus tard");
    }
}