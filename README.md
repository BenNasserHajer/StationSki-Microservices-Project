# StationSki - architecture microservices  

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


