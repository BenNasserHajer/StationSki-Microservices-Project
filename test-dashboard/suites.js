// Définition des suites de tests (même scénario que la collection Postman).
// Un test = une requête HTTP + ce qu'on attend en réponse.
const GW = (process.env.GATEWAY_URL || 'http://gateway-service:8085').replace(/\/$/, '');
const EUREKA = (process.env.EUREKA_URL || 'http://eureka-server:8761').replace(/\/$/, '');
const SKIER = process.env.SKIER_URL || 'http://skier-microservice:8082';
const REGISTRATION = process.env.REGISTRATION_URL || 'http://registration-microservice:8081';
const PAYMENT = process.env.PAYMENT_URL || 'http://payment-microservice:8083';
const CONFIG = process.env.CONFIG_URL || 'http://config-server:8888';

const eurekaStep = (app, label, minUp) => ({
  name: `Eureka : ${label} est enregistré et UP`,
  explain: `Le service ${app} doit apparaître dans l'annuaire Eureka avec le statut UP.`,
  eureka: app, minUp: minUp || 1,
});


// ---------- Étapes de préparation réutilisables (chaque scénario crée ses propres données) ----------
const T = '{{tag}}'; // heure du lancement : rend les noms uniques à chaque exécution
const prep = {
  skier: (key, firstName, dob = '2000-05-10') => ({ name: `Préparation : créer le skieur ${firstName}`, method: 'POST', path: '/skier/add', body: { firstName, lastName: 'Test ' + T, dateOfBirth: dob, city: 'Tunis' }, expect: [200], capture: { [key]: 'numSkier' } }),
  sub: (key, type = 'MONTHLY', start = '2026-01-01', price = 120.0) => ({ name: `Préparation : créer un abonnement ${type}`, method: 'POST', path: '/subscription/add', body: { startDate: start, price, typeSub: type }, expect: [200], capture: { [key]: 'numSub' } }),
  assign: (sk, sb) => ({ name: 'Préparation : affecter l\'abonnement au skieur', method: 'PUT', path: `/skier/assignToSub/{{${sk}}}/{{${sb}}}`, expect: [200] }),
  course: (key, type = 'COLLECTIVE_ADULT') => ({ name: `Préparation : créer un cours ${type}`, method: 'POST', path: '/course/add', body: { level: 1, typeCourse: type, support: 'SKI', price: 80.0, timeSlot: 2 }, expect: [200], capture: { [key]: 'numCourse' } }),
  instructor: (key, name = 'Sami') => ({ name: `Préparation : créer le moniteur ${name}`, method: 'POST', path: '/instructor/add', body: { firstName: name, lastName: 'Test ' + T, dateOfHire: '2020-01-01' }, expect: [200], capture: { [key]: 'numInstructor' } }),
  link: (ins, crs) => ({ name: 'Préparation : lier le moniteur au cours', method: 'PUT', path: `/instructor/{{${ins}}}/courses/{{${crs}}}`, expect: [200] }),
  avail: ins => ({ name: 'Préparation : disponibilité du moniteur (08h à 18h)', method: 'POST', path: `/planning/availability/{{${ins}}}`, body: { dayOfWeek: '{{slotDow}}', startTime: '08:00:00', endTime: '18:00:00', validFrom: '{{slotDay}}', validUntil: '{{slotDay}}' }, expect: [200] }),
};
const slotBody = (crs, ins, from, to, cap, day = '{{slotDay}}') => ({ courseId: `{{${crs}:int}}`, instructorId: `{{${ins}:int}}`, startTime: `${day}T${from}:00`, endTime: `${day}T${to}:00`, maxCapacity: cap });
const mkSlot = (name, crs, ins, from, to, cap, expect, capture, extra = {}) => ({ name, method: 'POST', path: '/planning/slots', body: slotBody(crs, ins, from, to, cap, extra.day), expect, ...(capture ? { capture: { [capture]: 'id' } } : {}), ...(extra.explain ? { explain: extra.explain } : {}) });
const reg = (name, sk, sl, expect, explain, capture) => ({ name, method: 'POST', path: `/registration/skier/{{${sk}}}/slot/{{${sl}}}`, expect, explain, ...(capture ? { capture: { [capture]: 'numRegistration' } } : {}) });
const pay = (name, body, expect, extra = {}) => ({ name, method: 'POST', path: '/payments', body, expect, ...extra });
const payBody = (sk, sb, amount, ref) => ({ skierId: `{{${sk}:int}}`, subscriptionId: `{{${sb}:int}}`, amount, method: 'CARD', ...(ref ? { transactionReference: ref } : {}) });

const suites = [
  {
    id: 'infra', title: '0. Infrastructure', auto: true,
    description: 'Les composants Spring Cloud et les services sont démarrés et en bonne santé.',
    steps: [
      { name: 'Gateway : liveness', method: 'GET', url: `${GW}/actuator/health/liveness`, expect: [200], explain: 'La Gateway (port 8085) répond.' },
      { name: 'Config Server : configuration de skier-microservice', method: 'GET', url: `${CONFIG}/skier-microservice/default`, expect: [200], explain: 'Le Config Server lit bien le dossier config-repo sur GitHub.' },
      eurekaStep('SKIER-MICROSERVICE', 'skier-microservice'),
      eurekaStep('REGISTRATION-MICROSERVICE', 'registration-microservice'),
      eurekaStep('PAYMENT-MICROSERVICE', 'payment-microservice'),
      eurekaStep('GATEWAY-SERVICE', 'gateway-service'),
      { name: 'Skier : liveness', method: 'GET', url: `${SKIER}/actuator/health/liveness`, expect: [200] },
      { name: 'Registration : liveness', method: 'GET', url: `${REGISTRATION}/actuator/health/liveness`, expect: [200] },
      { name: 'Payment : liveness', method: 'GET', url: `${PAYMENT}/actuator/health/liveness`, expect: [200] },
      { name: 'Prometheus prêt', method: 'GET', url: 'http://prometheus:9090/-/healthy', expect: [200], optional: true, explain: 'Supervision (facultatif).' },
      { name: 'Zipkin prêt', method: 'GET', url: 'http://zipkin:9411/health', expect: [200], optional: true, explain: 'Traçage (facultatif).' },
      { name: 'Axon Server prêt', method: 'GET', url: 'http://axonserver:8024/actuator/health', expect: [200], optional: true, explain: 'Serveur CQRS (facultatif).' },
    ],
  },
  {
    id: 'jwt', title: '1. Sécurité JWT', auto: true,
    description: 'Le jeton JWT est délivré (la sécurité est facultative : avertissement si elle est désactivée).',
    steps: [
      { name: 'Obtenir un jeton JWT', method: 'POST', path: '/auth/login', body: { username: 'admin', password: 'admin' }, expect: [200], capture: { token: 'token' }, optional: true,
        explain: 'POST /auth/login. Sans sécurité activée (APP_SECURITY_ENABLED=false), ce test est un avertissement, pas un échec.' },
    ],
  },
  {
    id: 'scenario', title: '2. Parcours complet', auto: true,
    description: 'Abonnement, skieur, cours, moniteur, planning, inscription, paiement : tout le parcours métier.',
    steps: [
      { name: '1. Créer un abonnement', method: 'POST', path: '/subscription/add', body: { startDate: '2026-01-01', price: 120.0, typeSub: 'MONTHLY' }, expect: [200], capture: { numSub: 'numSub' }, explain: 'Service Skier : crée un abonnement mensuel.' },
      { name: '2. Créer un skieur', method: 'POST', path: '/skier/add', body: { firstName: 'Amina', lastName: 'Ben Salah ' + T, dateOfBirth: '2000-05-10', city: 'Tunis' }, expect: [200], capture: { numSkier: 'numSkier' } },
      { name: '3. Affecter l\'abonnement au skieur', method: 'PUT', path: '/skier/assignToSub/{{numSkier}}/{{numSub}}', expect: [200] },
      { name: '4. Créer un cours adulte', method: 'POST', path: '/course/add', body: { level: 1, typeCourse: 'COLLECTIVE_ADULT', support: 'SKI', price: 80.0, timeSlot: 2 }, expect: [200], capture: { numCourse: 'numCourse' }, explain: 'Service Registration.' },
      { name: '5. Créer un moniteur', method: 'POST', path: '/instructor/add', body: { firstName: 'Sami', lastName: 'Trabelsi ' + T, dateOfHire: '2020-01-01' }, expect: [200], capture: { numInstructor: 'numInstructor' } },
      { name: '6. Lier moniteur et cours', method: 'PUT', path: '/instructor/{{numInstructor}}/courses/{{numCourse}}', expect: [200] },
      { name: '7. Disponibilité du moniteur', method: 'POST', path: '/planning/availability/{{numInstructor}}', body: { dayOfWeek: '{{slotDow}}', startTime: '08:00:00', endTime: '18:00:00', validFrom: '{{slotDay}}', validUntil: '{{slotDay}}' }, expect: [200] },
      { name: '8. Créer un créneau', method: 'POST', path: '/planning/slots', body: slotBody('numCourse', 'numInstructor', '10:00', '11:00', 6), expect: [200], capture: { slotId: 'id' } },
      { name: '9. Inscrire le skieur (appel Feign vers Skier)', method: 'POST', path: '/registration/skier/{{numSkier}}/slot/{{slotId}}', expect: [200], capture: { numRegistration: 'numRegistration' }, explain: 'Registration interroge Skier par Feign pour vérifier que le skieur existe.' },
      { name: '10. Même inscription deux fois → 409', method: 'POST', path: '/registration/skier/{{numSkier}}/slot/{{slotId}}', expect: [409], explain: 'Règle métier : pas de double inscription.' },
      { name: '11. Inscriptions du skieur', method: 'GET', path: '/registration/skier/{{numSkier}}', expect: [200] },
      pay('12. Enregistrer un paiement', payBody('numSkier', 'numSub', 120.0), [200], { capture: { paymentId: 'id' }, explain: 'Service Payment : vérifie le skieur et l\'abonnement chez Skier.' }),
      { name: '13. Passer le paiement à PAID', method: 'PUT', path: '/payments/{{paymentId}}/status', body: { status: 'PAID' }, expect: [200] },
      { name: '14. Remboursement partiel', method: 'POST', path: '/payments/{{paymentId}}/refunds', body: { amount: 20.0, reason: 'Geste commercial' }, expect: [200] },
      { name: '15. Reçu', method: 'GET', path: '/payments/{{paymentId}}/receipt', expect: [200] },
    ],
  },
  {
    id: 'inscr', title: '3. Inscriptions refusées', auto: true,
    description: 'Règles métier de l\'inscription : créneau complet, double inscription, âge, même cours la même semaine, identifiants invalides.',
    steps: [
      prep.skier('rA', 'Adulte A'), prep.skier('rB', 'Adulte B'), prep.skier('rC', 'Enfant C', '2018-01-01'),
      prep.course('rCrs'), prep.instructor('rIns'), prep.link('rIns', 'rCrs'), prep.avail('rIns'),
      mkSlot('Préparation : créneau 10h-11h, capacité 1', 'rCrs', 'rIns', '10:00', '11:00', 1, [200], 'rS1'),
      mkSlot('Préparation : créneau 12h-13h, capacité 6', 'rCrs', 'rIns', '12:00', '13:00', 6, [200], 'rS2'),
      reg('Adulte A s\'inscrit au créneau de 10h', 'rA', 'rS1', [200], 'Cas normal : inscription acceptée.'),
      { name: 'Le créneau devient FULL (capacité 1 atteinte)', method: 'GET', path: '/planning/slots/{{rS1}}', expect: [200], json: { status: 'FULL' }, explain: 'Dès que la dernière place est prise, le créneau est marqué complet.' },
      reg('Même inscription deux fois → 409', 'rA', 'rS1', [409], 'Pas de double inscription.'),
      reg('Adulte B sur un créneau complet → 409', 'rB', 'rS1', [409], 'Créneau complet : plus de place.'),
      reg('Enfant C (8 ans) dans un cours adulte → 409', 'rC', 'rS2', [409], 'Règle d\'âge : seuil de 16 ans entre cours enfants et adultes.'),
      reg('Adulte A, même cours la même semaine → 409', 'rA', 'rS2', [409], 'Un skieur ne peut pas suivre deux fois le même cours dans la même semaine.'),
      reg('Adulte B s\'inscrit au créneau de 12h → 200', 'rB', 'rS2', [200], 'Cas normal : B n\'a pas encore ce cours cette semaine.'),
      { name: 'Identifiants invalides (0 et 0) → 400', method: 'POST', path: '/registration/skier/0/slot/0', expect: [400], explain: 'Refus avant tout appel à un autre service.' },
      reg('Créneau inexistant → 404', 'rA', 'nonexistent', [404]),
      { name: 'Skieur inexistant → 404', method: 'POST', path: '/registration/skier/999999/slot/{{rS2}}', expect: [404], explain: 'Registration interroge Skier (Feign) : skieur introuvable.' },
      { name: 'Inscriptions de l\'adulte A', method: 'GET', path: '/registration/skier/{{rA}}', expect: [200] },
    ],
  },
  {
    id: 'planning', title: '4. Planning du moniteur', auto: true,
    description: 'Règles de création des créneaux : chevauchement, disponibilités, capacité, date passée, moniteur non lié au cours.',
    steps: [
      prep.course('pCrs'), prep.course('pCrs2', 'COLLECTIVE_CHILDREN'), prep.instructor('pIns'), prep.link('pIns', 'pCrs'), prep.avail('pIns'),
      mkSlot('Créneau 10h-11h → accepté', 'pCrs', 'pIns', '10:00', '11:00', 6, [200], 'pS1'),
      mkSlot('Créneau 11h-12h juste après → accepté', 'pCrs', 'pIns', '11:00', '12:00', 6, [200], 'pS2', { explain: 'Deux créneaux qui se suivent ne se chevauchent pas.' }),
      mkSlot('Créneau 10h30-11h30 qui chevauche → 409', 'pCrs', 'pIns', '10:30', '11:30', 6, [409], null, { explain: 'Le moniteur a déjà un cours sur ce créneau.' }),
      mkSlot('Créneau 19h-20h hors disponibilités → 409', 'pCrs', 'pIns', '19:00', '20:00', 6, [409], null, { explain: 'Le moniteur est disponible de 8h à 18h seulement.' }),
      mkSlot('Capacité 7 en cours collectif → 400', 'pCrs', 'pIns', '14:00', '15:00', 7, [400], null, { explain: 'Maximum 6 en collectif, 1 en individuel.' }),
      mkSlot('Créneau dans le passé → 400', 'pCrs', 'pIns', '14:00', '15:00', 6, [400], null, { day: '{{pastDay}}', explain: 'Un créneau doit être dans le futur.' }),
      mkSlot('Fin avant le début → 400', 'pCrs', 'pIns', '16:00', '15:00', 6, [400]),
      mkSlot('Cours non associé au moniteur → 409', 'pCrs2', 'pIns', '16:00', '17:00', 6, [409], null, { explain: 'Le moniteur n\'enseigne pas ce cours.' }),
      { name: 'Disponibilité invalide (début après la fin) → 400', method: 'POST', path: '/planning/availability/{{pIns}}', body: { dayOfWeek: '{{slotDow}}', startTime: '18:00:00', endTime: '08:00:00', validFrom: '{{slotDay}}', validUntil: '{{slotDay}}' }, expect: [400] },
      { name: 'Disponibilités du moniteur', method: 'GET', path: '/planning/instructors/{{pIns}}/availability', expect: [200] },
      { name: 'Annuler le créneau de 11h', method: 'DELETE', path: '/planning/slots/{{pS2}}', expect: [200, 204], explain: 'Un créneau futur peut être annulé.' },
    ],
  },
  {
    id: 'paiement', title: '5. Paiement et remboursement', auto: true,
    description: 'Cycle de vie d\'un paiement : PENDING, PAID, remboursements partiels et totaux, cas refusés.',
    steps: [
      prep.skier('yS', 'Paiement'), prep.sub('yA'), prep.sub('yB', 'ANNUAL'), prep.assign('yS', 'yA'),
      pay('Enregistrer un paiement → PENDING', payBody('yS', 'yA', 120.0, 'TX-' + T), [200], { capture: { yP: 'id' }, json: { status: 'PENDING' } }),
      pay('Même référence de transaction → 409', payBody('yS', 'yA', 120.0, 'TX-' + T), [409], { explain: 'Une référence de transaction ne peut être utilisée qu\'une fois.' }),
      { name: 'Remboursement d\'un paiement PENDING → 409', method: 'POST', path: '/payments/{{yP}}/refunds', body: { amount: 20.0, reason: 'Test' }, expect: [409], explain: 'Seul un paiement encaissé est remboursable.' },
      { name: 'Passer à PAID', method: 'PUT', path: '/payments/{{yP}}/status', body: { status: 'PAID' }, expect: [200], json: { status: 'PAID' } },
      { name: 'PAID vers FAILED → 409', method: 'PUT', path: '/payments/{{yP}}/status', body: { status: 'FAILED' }, expect: [409], explain: 'Transitions autorisées : PENDING vers PAID ou FAILED.' },
      { name: 'Remboursement partiel de 20', method: 'POST', path: '/payments/{{yP}}/refunds', body: { amount: 20.0, reason: 'Geste commercial' }, expect: [200] },
      { name: 'Le statut devient PARTIALLY_REFUNDED', method: 'GET', path: '/payments/{{yP}}', expect: [200], json: { status: 'PARTIALLY_REFUNDED' } },
      { name: 'Remboursement de 200 (plus que le reste) → 409', method: 'POST', path: '/payments/{{yP}}/refunds', body: { amount: 200.0, reason: 'Trop' }, expect: [409], explain: 'Remboursement supérieur au montant restant.' },
      { name: 'Remboursement du reste (100)', method: 'POST', path: '/payments/{{yP}}/refunds', body: { amount: 100.0, reason: 'Solde' }, expect: [200] },
      { name: 'Le statut devient REFUNDED', method: 'GET', path: '/payments/{{yP}}', expect: [200], json: { status: 'REFUNDED' } },
      { name: 'Un remboursement de plus → 409', method: 'POST', path: '/payments/{{yP}}/refunds', body: { amount: 1.0, reason: 'Encore' }, expect: [409] },
      { name: 'Historique des remboursements', method: 'GET', path: '/payments/{{yP}}/refunds', expect: [200] },
      { name: 'Reçu du paiement', method: 'GET', path: '/payments/{{yP}}/receipt', expect: [200] },
      pay('Montant 0 → 400', payBody('yS', 'yA', 0), [400]),
      pay('Montant négatif → 400', payBody('yS', 'yA', -5.0), [400]),
      pay('Abonnement non affecté à ce skieur → 409', payBody('yS', 'yB', 120.0), [409], { explain: 'Payment vérifie chez Skier que l\'abonnement appartient bien au skieur.' }),
      { name: 'Paiements du skieur', method: 'GET', path: '/payments/skier/{{yS}}', expect: [200] },
    ],
  },
  {
    id: 'abonnement', title: '6. Règles d\'abonnement', auto: true,
    description: 'La date de fin est calculée selon le type ; les données invalides sont refusées.',
    steps: [
      { name: 'Mensuel du 31/01/2026 → fin le 28/02/2026', method: 'POST', path: '/subscription/add', body: { startDate: '2026-01-31', price: 100.0, typeSub: 'MONTHLY' }, expect: [200], json: { endDate: '2026-02-28' }, capture: { bM: 'numSub' }, explain: 'Un mois calendaire : le 31 janvier + 1 mois = 28 février.' },
      { name: 'Semestriel du 10/03/2026 → fin le 10/09/2026', method: 'POST', path: '/subscription/add', body: { startDate: '2026-03-10', price: 500.0, typeSub: 'SEMESTRIEL' }, expect: [200], json: { endDate: '2026-09-10' } },
      { name: 'Annuel du 10/03/2026 → fin le 10/03/2027', method: 'POST', path: '/subscription/add', body: { startDate: '2026-03-10', price: 900.0, typeSub: 'ANNUAL' }, expect: [200], json: { endDate: '2027-03-10' } },
      { name: 'Prix négatif → 400', method: 'POST', path: '/subscription/add', body: { startDate: '2026-03-10', price: -10.0, typeSub: 'MONTHLY' }, expect: [400] },
      { name: 'Type manquant → 400', method: 'POST', path: '/subscription/add', body: { startDate: '2026-03-10', price: 100.0 }, expect: [400] },
      { name: 'Lire un abonnement', method: 'GET', path: '/subscription/get/{{bM}}', expect: [200], needs: ['bM'] },
      { name: 'Abonnement inexistant → 404', method: 'GET', path: '/subscription/get/999999', expect: [404] },
      { name: 'Lister les abonnements mensuels', method: 'GET', path: '/subscription/all/MONTHLY', expect: [200] },
    ],
  },
  {
    id: 'cqrs', title: '7. CQRS avec Axon', auto: true,
    description: 'Une commande écrit, une requête lit un modèle séparé (table payment_view).',
    steps: [
      prep.skier('qS', 'Cqrs'), prep.sub('qA'), prep.assign('qS', 'qA'),
      { name: 'Commande : enregistrer un paiement', method: 'POST', path: '/payments/cqrs', body: { skierId: '{{qS:int}}', subscriptionId: '{{qA:int}}', amount: 50.0, method: 'CARD' }, expect: [200, 201, 202], capture: { qId: 'paymentId' }, needs: ['qS', 'qA'], explain: 'Écriture : commande envoyée via Axon Server.' },
      { name: 'Requête : lire le paiement par id', method: 'GET', path: '/payments/cqrs/{{qId}}', expect: [200], retries: 6, delayMs: 1000, needs: ['qId'], explain: 'Lecture dans payment_view (peut prendre une seconde : cohérence éventuelle).' },
      { name: 'Requête : lire les paiements du skieur', method: 'GET', path: '/payments/cqrs/skier/{{qS}}', expect: [200], retries: 6, delayMs: 1000, needs: ['qS'] },
    ],
  },
  {
    id: 'lb', title: '8. Load balancing', auto: true,
    description: 'Six appels : les réponses alternent entre les deux instances du service Skier.',
    steps: [
      ...[1, 2, 3, 4, 5, 6].map(i => ({ name: `Appel ${i} : quelle instance répond ?`, method: 'GET', path: '/skier/instance', expect: [200], collectInstance: true })),
      { name: 'Au moins 2 instances distinctes ont répondu', balance: true, explain: 'Nécessite le profil lb : docker compose --profile lb up -d skier-microservice-2.' },
    ],
  },
  {
    id: 'errors', title: '9. Erreurs et résilience', auto: true,
    description: 'Les erreurs sont renvoyées proprement (404, 400, message de repli).',
    steps: [
      prep.skier('eS', 'Erreurs'),
      { name: 'Skieur inexistant → 404', method: 'GET', path: '/skier/get/999999', expect: [404] },
      { name: 'Inscription avec ids invalides → 400', method: 'POST', path: '/registration/skier/0/slot/0', expect: [400] },
      { name: 'Route inconnue sur la Gateway → 404', method: 'GET', path: '/route-inconnue/test', expect: [404] },
      { name: 'Inscriptions du skieur : 200, ou 503 contrôlé si un service est arrêté', method: 'GET', path: '/registration/skier/{{eS}}', expect: [200, 503], needs: ['eS'], explain: 'Le message de repli remplace une erreur brute.' },
    ],
  },
  {
    id: 'panne', title: '10. Expérience de panne', auto: false, destructive: true,
    description: 'Arrête les services Skier, vérifie le message de repli, puis les redémarre. Nécessite l\'accès à Docker.',
    steps: [
      { name: 'Accès à Docker disponible', docker: 'ping' },
      { name: 'Avant la panne : GET /skier/all → 200', method: 'GET', path: '/skier/all', expect: [200] },
      { name: 'Arrêt de skier-microservice et skier-microservice-2', docker: 'stop', containers: ['skier-microservice-2', 'skier-microservice'] },
      { name: 'Pendant la panne : la Gateway répond 503 (message de repli)', method: 'GET', path: '/skier/all', expect: [503], retries: 12, delayMs: 3000, contains: 'indisponible', explain: 'Circuit breaker de la Gateway + FallbackController.' },
      { name: 'Les autres services répondent toujours : GET /course/all → 200', method: 'GET', path: '/course/all', expect: [200], explain: 'Une panne ne se propage pas aux autres services.' },
      { name: 'Registration : 200, ou 503 contrôlé', method: 'GET', path: '/registration/skier/1', expect: [200, 503] },
      { name: 'Redémarrage de skier-microservice et skier-microservice-2', docker: 'start', containers: ['skier-microservice', 'skier-microservice-2'] },
      { name: 'Reprise : GET /skier/all revient à 200 (attendre le healthcheck)', method: 'GET', path: '/skier/all', expect: [200], retries: 60, delayMs: 5000, explain: 'Le démarrage de Skier peut prendre quelques minutes.' },
    ],
  },
  {
    id: 'panne-reg', title: '11. Panne du service Registration', auto: false, destructive: true,
    description: 'Arrête Registration : la Gateway répond 503 pour ses routes, les autres services continuent. Puis reprise.',
    steps: [
      { name: 'Accès à Docker disponible', docker: 'ping' },
      { name: 'Avant la panne : GET /course/all → 200', method: 'GET', path: '/course/all', expect: [200] },
      { name: 'Arrêt de registration-microservice', docker: 'stop', containers: ['registration-microservice'] },
      { name: 'Pendant la panne : /course/all → 503 (message de repli de la Gateway)', method: 'GET', path: '/course/all', expect: [503], retries: 12, delayMs: 3000, contains: 'indisponible', explain: 'Circuit breaker de la Gateway sur les routes de Registration.' },
      { name: 'Le service Skier répond toujours : GET /skier/all → 200', method: 'GET', path: '/skier/all', expect: [200], explain: 'La panne reste isolée.' },
      { name: 'Redémarrage de registration-microservice', docker: 'start', containers: ['registration-microservice'] },
      { name: 'Reprise : GET /course/all revient à 200', method: 'GET', path: '/course/all', expect: [200], retries: 60, delayMs: 5000 },
    ],
  },
  {
    id: 'panne-pay', title: '12. Panne du service Payment', auto: false, destructive: true,
    description: 'Arrête Payment : la Gateway répond 503 pour /payments, les autres services continuent. Puis reprise.',
    steps: [
      { name: 'Accès à Docker disponible', docker: 'ping' },
      { name: 'Arrêt de payment-microservice', docker: 'stop', containers: ['payment-microservice'] },
      { name: 'Pendant la panne : /payments/1 → 503 (message de repli)', method: 'GET', path: '/payments/1', expect: [503], retries: 12, delayMs: 3000, contains: 'indisponible' },
      { name: 'Le service Skier répond toujours : GET /skier/all → 200', method: 'GET', path: '/skier/all', expect: [200] },
      { name: 'Le service Registration répond toujours : GET /course/all → 200', method: 'GET', path: '/course/all', expect: [200] },
      { name: 'Redémarrage de payment-microservice', docker: 'start', containers: ['payment-microservice'] },
      { name: 'Reprise : /payments/1 ne répond plus 503 (200 ou 404)', method: 'GET', path: '/payments/1', expect: [200, 404], retries: 60, delayMs: 5000, explain: 'Payment peut attendre Axon Server au démarrage : compter quelques minutes.' },
    ],
  },
  {
    id: 'panne-db', title: '13. Panne de la base de données', auto: false, destructive: true,
    description: 'Arrête MySQL : les services restent vivants (liveness 200) et répondent 503 proprement. Puis reprise.',
    steps: [
      { name: 'Accès à Docker disponible', docker: 'ping' },
      { name: 'Avant la panne : GET /skier/all → 200', method: 'GET', path: '/skier/all', expect: [200] },
      { name: 'Arrêt de MySQL', docker: 'stop', containers: ['mysql'] },
      { name: 'Pendant la panne : GET /skier/all → 503 (erreur propre)', method: 'GET', path: '/skier/all', expect: [503], retries: 10, delayMs: 3000, explain: 'ApiExceptionHandler.databaseUnavailable : timeout de connexion de 3 s puis 503, au lieu d\'une erreur brute.' },
      { name: 'Le service reste vivant : liveness de Skier → 200', method: 'GET', url: `${SKIER}/actuator/health/liveness`, expect: [200], explain: 'Le healthcheck ne dépend pas de MySQL : autoheal ne redémarre donc pas le service inutilement.' },
      { name: 'Le Config Server répond toujours (il lit GitHub, pas MySQL)', method: 'GET', url: `${CONFIG}/skier-microservice/default`, expect: [200] },
      { name: 'Redémarrage de MySQL', docker: 'start', containers: ['mysql'] },
      { name: 'Reprise : GET /skier/all revient à 200', method: 'GET', path: '/skier/all', expect: [200], retries: 60, delayMs: 5000, explain: 'Le pool de connexions se rétablit une fois MySQL de nouveau prêt.' },
    ],
  },
];

module.exports = { suites, GW, EUREKA };
