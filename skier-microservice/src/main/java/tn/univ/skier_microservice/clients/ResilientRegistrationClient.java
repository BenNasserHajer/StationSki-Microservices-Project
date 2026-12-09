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
public class ResilientRegistrationClient {

    private final RegistrationClient registrationClient;

    @Retry(name = "registrationService", fallbackMethod = "fallback")
    @CircuitBreaker(name = "registrationService")
    @RateLimiter(name = "registrationService")
    public List<Map<String, Object>> bySkier(Long skierId) {
        return registrationClient.bySkier(skierId);
    }

    private List<Map<String, Object>> fallback(Long skierId, RequestNotPermitted e) {
        log.warn("Rate limiter: trop d'appels vers registration-microservice");
        throw new BusinessException(HttpStatus.TOO_MANY_REQUESTS, "Trop de requêtes, réessayez dans un instant");
    }

    private List<Map<String, Object>> fallback(Long skierId, CallNotPermittedException e) {
        log.warn("Circuit breaker ouvert: registration-microservice indisponible");
        throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, "Service inscriptions indisponible, réessayez plus tard");
    }

    private List<Map<String, Object>> fallback(Long skierId, Throwable t) {
        log.warn("Appel à registration-microservice échoué après 3 tentatives: {}", t.toString());
        throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, "Service inscriptions indisponible, réessayez plus tard");
    }
}