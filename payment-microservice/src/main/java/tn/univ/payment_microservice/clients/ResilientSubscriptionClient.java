package tn.univ.payment_microservice.clients;

import feign.FeignException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.ratelimiter.RequestNotPermitted;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import tn.univ.payment_microservice.services.BusinessException;

@Slf4j
@Component
@RequiredArgsConstructor
public class ResilientSubscriptionClient {

    private final SubscriptionClient subscriptionClient;

    @Retry(name = "skierService", fallbackMethod = "fallback")
    @CircuitBreaker(name = "skierService")
    @RateLimiter(name = "skierService")
    public SubscriptionDto getSubscription(Long id) {
        return subscriptionClient.getSubscription(id);
    }

    private SubscriptionDto fallback(Long id, FeignException.NotFound e) {
        throw BusinessException.missing("Abonnement");
    }

    private SubscriptionDto fallback(Long id, RequestNotPermitted e) {
        log.warn("Rate limiter: trop d'appels vers skier-microservice");
        throw new BusinessException(HttpStatus.TOO_MANY_REQUESTS, "Trop de requêtes, réessayez dans un instant");
    }

    private SubscriptionDto fallback(Long id, CallNotPermittedException e) {
        log.warn("Circuit breaker ouvert: skier-microservice indisponible");
        throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, "Service skieur indisponible, réessayez plus tard");
    }

    private SubscriptionDto fallback(Long id, Throwable t) {
        log.warn("Appel à skier-microservice échoué après 3 tentatives: {}", t.toString());
        throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, "Service skieur indisponible, réessayez plus tard");
    }
}