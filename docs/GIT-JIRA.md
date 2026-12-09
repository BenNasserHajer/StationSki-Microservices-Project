# Plan Git / JIRA

## Dépôts
- `stationski-config-repo` (public) : fichiers `*.yml` lus par le Config Server.
- `stationski-microservices` : code (config-server, eureka-server, gateway-service, skier, registration, payment), docker-compose, monitoring.
- `stationski-frontend` : Angular.

## JIRA : projet SKI
| Epic | Tickets |
|---|---|
| SKI-1 Décomposition | SKI-2 Extraire skier-microservice ; SKI-3 Extraire registration ; SKI-4 Extraire payment ; SKI-5 Remplacer les relations JPA par ids + Feign |
| SKI-6 Infrastructure Spring Cloud | SKI-7 Config Server + config-repo ; SKI-8 Eureka ; SKI-9 Gateway (routes) |
| SKI-10 Résilience | SKI-11 Retry/RateLimiter/CircuitBreaker (Feign) ; SKI-12 Circuit breaker gateway + fallback ; SKI-13 Gestion BD indisponible (503) |
| SKI-14 CQRS | SKI-15 Axon Server ; SKI-16 Commandes/événements/aggregate paiement ; SKI-17 Read model + requêtes |
| SKI-18 Observabilité | SKI-19 Actuator + Prometheus ; SKI-20 Grafana dashboard ; SKI-21 Zipkin |
| SKI-22 Docker / DevOps | SKI-23 Dockerfiles ; SKI-24 docker-compose ; SKI-25 healthchecks + autoheal ; SKI-26 SonarQube |
| SKI-27 Qualité | SKI-28 Tests JUnit ; SKI-29 Postman |
| SKI-30 Bonus | SKI-31 Load balancing (2 instances) ; SKI-32 Swagger agrégé ; SKI-33 JWT gateway |

## Branches (Git Flow simplifié)
`main` (stable) <- `develop` <- `feature/SKI-<n>-description`
Exemples : `feature/SKI-11-resilience-feign`, `feature/SKI-16-axon-payment`.

## Commits
Format : `SKI-<n>: verbe + objet` (ex. `SKI-12: ajoute circuit breaker et fallback sur la gateway`).
Un commit = un changement logique. Pull request vers `develop`, relue puis fusionnée ; `develop` -> `main` à la fin de chaque sprint.

## Sprints proposés
1. Décomposition + Config/Eureka/Gateway
2. Feign + résilience + CQRS
3. Docker + monitoring + Sonar
4. Tests + bonus + documentation

## Checklist avant rendu
- Chaque dépôt a un README (lancement, ports, URLs).
- Tickets JIRA en « Done » liés aux commits.
- Captures : board JIRA, graphe des branches, pipeline/Sonar.
