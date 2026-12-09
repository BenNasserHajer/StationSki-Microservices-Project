package tn.univ.registration_microservice.clients;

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
import tn.univ.registration_microservice.services.BusinessException;

/**
 * Enveloppe de SkierClient : protège chaque appel au skier-microservice.
 * Classe séparée (et non une méthode privée de RegistrationServicesImpl) car Spring n'applique
 * les annotations Resilience4j que lorsqu'on passe par un autre bean.
 * Réglages : voir registration-microservice.yml (instance "skierService").
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ResilientSkierClient {

    private final SkierClient skierClient;

    // Retry est l'annotation extérieure : il réessaie (3 fois, 500 ms) puis appelle le fallback.
    @Retry(name = "skierService", fallbackMethod = "fallback")
    @CircuitBreaker(name = "skierService")
    @RateLimiter(name = "skierService")
    public SkierDto getSkier(Long id) {
        return skierClient.getSkier(id);
    }

    // Skieur inexistant : réponse normale, pas une panne -> 404 métier
    private SkierDto fallback(Long id, FeignException.NotFound e) {
        throw BusinessException.missing("Skieur");
    }

    // Plus de 5 appels par seconde -> 429
    private SkierDto fallback(Long id, RequestNotPermitted e) {
        log.warn("Rate limiter : trop d'appels vers skier-microservice");
        throw new BusinessException(HttpStatus.TOO_MANY_REQUESTS, "Trop de requêtes, réessayez dans un instant");
    }

    // Circuit ouvert -> 503 immédiat
    private SkierDto fallback(Long id, CallNotPermittedException e) {
        log.warn("Circuit breaker ouvert : skier-microservice considéré indisponible");
        throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, "Service skieur indisponible (circuit ouvert), réessayez plus tard");
    }

    // Tout le reste (service arrêté, timeout 5 s, réponse invalide, mauvaise URL...) -> 503
    private SkierDto fallback(Long id, Throwable t) {
        log.warn("Appel à skier-microservice échoué après 3 tentatives : {}", t.toString());
        throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, "Service skieur indisponible, réessayez plus tard");
    }
}
