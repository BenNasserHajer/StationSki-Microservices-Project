# Tableau de bord des tests

Page web qui exécute le scénario complet sur la Gateway et affiche les résultats en direct
(réussi / échec / avertissement, code HTTP, durée, requête et réponse).

## Lancer
1. Copier ce dossier `test-dashboard/` à la racine du projet (à côté de `docker-compose.yml`).
2. Ajouter dans `docker-compose.yml`, sous `services:`, le contenu de `docker-compose.snippet.yml`.
3. `docker compose up -d --build test-dashboard`
4. Ouvrir http://localhost:8090

## Suites de tests
0 Infrastructure · 1 Sécurité JWT (facultative) · 2 Scénario complet (15 étapes) · 3 CQRS Axon ·
4 Load balancing · 5 Erreurs et résilience · 6 Expérience de panne (arrête puis redémarre Skier).
La suite 6 n'est pas lancée par « Lancer tous les tests » : on la lance à part, depuis la liste.

## Automatisation
Le menu « Automatique » relance toutes les suites (sauf la panne) toutes les N minutes.
Pour l'activer dès le démarrage : variable `AUTO_RUN_MINUTES` dans le compose.

## Remarques
- Le socket Docker est monté pour pouvoir arrêter et démarrer les services Skier (suite 6 et boutons).
  Sans lui, le reste fonctionne ; seule la simulation de panne est désactivée.
- Pas de dépendance npm : uniquement Node.js 20.
