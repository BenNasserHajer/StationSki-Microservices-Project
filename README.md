# StationSki - architecture microservices avec frontend

| Dossier | Rôle | Port |
|---|---|---|
| config-server | configuration centralisée (lit GitHub config-repo) | 8888 |
| eureka-server | annuaire des services | 8761 |
| skier-microservice | Skier, Subscription, Piste (skier_db) + résilience vers inscriptions/paiements | 8082 |
| registration-microservice | Registration, Planning, Course, Instructor (registration_db) + résilience vers skier | 8081 |
| payment-microservice | Payment, Refund + CQRS/Axon (payment_db) + résilience vers skier | 8083 |
| gateway-service | porte d'entrée (routes + CORS pour Angular) | 8085 |
| frontend | application Angular servie par Nginx | 8080 (Docker) |
| config-repo | fichiers à pousser sur GitHub (dépôt public BenNasserHajer/config-repo) | - |
| monitoring | Docker : Zipkin, Prometheus, Grafana | 9411 / 9090 / 3000 |

Les appels interservices protégés utilisent Retry (3 tentatives au total, 500 ms d'attente),
Rate Limiter (5 appels/s) et Circuit Breaker (seuil d'échec de 50 %). Les paramètres sont
dans `config-repo`; comme Config Server les lit depuis GitHub, il faut publier les fichiers
de configuration modifiés dans ce dépôt pour appliquer ces réglages.

Ordre de démarrage : MySQL, Axon Server (docker run -d --name axonserver -p 8024:8024 -p 8124:8124 axoniq/axonserver),
config-server, eureka-server, skier, payment, registration, gateway. Puis (docker compose up -d) dans monitoring.

Dans chaque projet : mvn clean compile, puis mvn spring-boot:run.
Java 17, Spring Boot 3.1.5, Spring Cloud 2022.0.4.

## Tout lancer avec Docker (sans terminal par service)
Docker Desktop ouvert (conseillé : au moins 6 Go de mémoire dans Settings > Resources), puis à la racine :

    docker compose up -d --build     (première fois : plusieurs minutes)
    docker compose ps                (tout doit être "running" / "healthy")
    docker compose logs -f gateway-service
    docker compose down              (arrêter)

Adresses : frontend http://localhost:8080, gateway http://localhost:8085, Eureka http://localhost:8761, Axon http://localhost:8024,
Zipkin http://localhost:9411, Prometheus http://localhost:9090, Grafana http://localhost:3000 (admin/admin),
MySQL depuis Windows : localhost:3307 (root, sans mot de passe).
Health checks HTTP : Config Server http://localhost:8888/actuator/health, Eureka http://localhost:8761/actuator/health.
Hors Docker, Angular reste accessible sur http://localhost:4200 avec `cd frontend` puis `npm start` (proxy vers http://localhost:8085).

## Qualité du code : SonarQube
    docker compose --profile sonar up -d sonarqube      (attendre ~2 min) puis http://localhost:9000 (admin / admin)
Créer un jeton : My Account > Security > Generate Token. Puis, dans chaque service :

    mvn clean verify org.sonarsource.scanner.maven:sonar-maven-plugin:3.9.1.2184:sonar -Dsonar.token=VOTRE_JETON

Chaque service apparaît comme un projet SonarQube. La couverture reste à 0 % tant qu'il n'y a pas de tests.

## Robustesse (pannes)
- Tous les conteneurs : `restart: unless-stopped`. Les 4 services Java ont un healthcheck (`/actuator/health/liveness`)
  et le conteneur `autoheal` redémarre ceux qui deviennent "unhealthy".
- Service appelé en panne : Retry, Rate Limiter, Circuit Breaker et fallback (registration, payment, skier).
- La gateway a un Circuit Breaker par route, avec une réponse 503 de secours (`/fallback/<service>`).
- Base MySQL en panne : réponse 503 "Base de données indisponible", reconnexion automatique au retour.


## Ajouts : bonus et qualité

**Tests unitaires** : `mvn test` dans chaque microservice (JUnit 5 + Mockito, sans base ni réseau). Avec Sonar : `mvn verify sonar:sonar`.

**Load balancing** : `docker compose --profile lb up -d skier-microservice-2`, puis répéter `curl http://localhost:8085/skier/instance` : le champ `instance` alterne.

**Swagger agrégé** : http://localhost:8085/swagger-ui.html (choisir le service en haut à droite). « Try it out » peut viser l'adresse propre du service.

**JWT (optionnel)** : `APP_SECURITY_ENABLED=true docker compose up -d gateway-service`, puis `POST /auth/login` avec `{"username":"admin","password":"admin"}` et l'en-tête `Authorization: Bearer <token>`. Changer le secret et le mot de passe hors du config-repo public.

**Grafana** : http://localhost:3000, dossier StationSki, dashboard préchargé.

**Postman** : importer `postman/StationSki.postman_collection.json`, lancer le dossier « Scénario complet ».

**Documents** : `docs/GIT-JIRA.md`, `docs/FICHE-REVISION.md`.
