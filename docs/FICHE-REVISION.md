# Fiche de révision orale - StationSki

**Pourquoi des microservices ?** Déploiement et montée en charge indépendants, équipes autonomes, pannes isolées. Coût : complexité réseau, cohérence des données.

**Découpage :** skier (8082, skier_db), registration (8081, registration_db), payment (8083, payment_db). Une base par service.

**Config Server (8888) :** configuration centralisée dans un dépôt Git (config-repo). Les services lisent `spring.config.import=configserver:...`. Le dépôt est public : jamais de mot de passe dedans.

**Eureka (8761) :** annuaire. Chaque service s'enregistre ; les autres le trouvent par son nom, pas par IP.

**Gateway (8085) :** point d'entrée unique, routes `lb://nom-service`, répartition de charge, circuit breaker + fallback, CORS, JWT optionnel.

**Feign :** client HTTP déclaratif entre services. `ResilientXxxClient` enveloppe Feign avec Resilience4j (les annotations ne marchent pas sur une méthode privée du même objet, d'où la classe séparée).

**Resilience4j :**
- Retry : réessaie après un échec passager.
- RateLimiter : limite le nombre d'appels, sinon 429.
- CircuitBreaker : CLOSED (normal) -> OPEN (trop d'échecs, appels refusés tout de suite, 503) -> HALF_OPEN (quelques essais) -> CLOSED si OK.
- Fallback : réponse de secours contrôlée au lieu d'une erreur brute.
- Retry est la couche externe pour pouvoir réessayer et porter le fallback.

**CQRS + Axon :** séparer écriture (Commande -> Aggregate -> Événement) et lecture (projection dans `payment_view`). Axon Server stocke les événements. Avantages : historique, lecture optimisée. Limite : cohérence éventuelle.

**Observabilité :** Actuator + Micrometer exposent `/actuator/prometheus` ; Prometheus collecte ; Grafana affiche (dashboard provisionné) ; Zipkin trace une requête à travers les services.

**Docker :** Dockerfile multi-étapes (build Maven puis JRE). Compose : tous les services, MySQL, Axon, Prometheus, Grafana, Zipkin. `restart: unless-stopped` + healthcheck sur `/actuator/health/liveness` + autoheal pour redémarrer un conteneur bloqué. Le liveness ne dépend pas de MySQL, pour éviter des redémarrages en boucle.

**Base indisponible :** timeout Hikari 3 s, puis réponse 503 « base indisponible ».

**Load balancing :** 2 instances de skier (`--profile lb`), `GET /skier/instance` montre le hostname qui répond ; la gateway alterne.

**Swagger agrégé :** gateway `/swagger-ui.html`, une entrée par service.

**JWT :** `APP_SECURITY_ENABLED=true`, `POST /auth/login` -> jeton HS256 ; filtre global de la gateway vérifie `Authorization: Bearer`. Désactivé par défaut car le front n'a pas de login.

**SonarQube + JaCoCo :** analyse qualité et couverture des tests JUnit.

**Limites à citer honnêtement :** plus de clés étrangères entre bases, pas de transaction globale (pas de commit distribué ; saga possible), verrous distribués perdus, cohérence éventuelle, plus de complexité d'exploitation.

**Questions pièges**
- Pourquoi pas CQRS partout ? Utile surtout là où lecture/écriture et historique diffèrent (paiements).
- Que se passe-t-il si registration tombe ? Retry, circuit ouvert, fallback 503 ; les autres services continuent.
- Différence Eureka / Gateway ? Annuaire vs porte d'entrée.
- Pourquoi `lb://` ? Résolution via Eureka + répartition.
