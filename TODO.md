# TODO — plan de réalisation

Remplacer les noms génériques par les noms des membres. Les tâches marquées **A/B** sont à réaliser ensemble ou à relire par l’autre personne.

## Étape 0 — cadrage (A/B)

- [ ] Confirmer le domaine avec l’enseignant : réservation de ressources de laboratoire (ou domaine alternatif).
- [ ] Vérifier précisément les variantes d’algorithmes exigées en cours, notamment « Chandy REQUEST/RELEASE » et l’algorithme de détection d’interblocage.
- [ ] Définir les objectifs, les scénarios et les critères d’évaluation.
- [ ] Remplacer les rôles Étudiant·e A/B par les noms et convenir des créneaux de synchronisation.

## Étape 1 — analyse et conception

**Étudiant·e A — analyse / synchronisation**

- [ ] Décrire les processus, événements, messages et hypothèses du simulateur.
- [ ] Concevoir les horloges de Lamport et vectorielles.
- [ ] Concevoir le snapshot de Chandy–Lamport et les coupures cohérentes.
- [ ] Définir les invariants et scénarios de test.

**Étudiant·e B — application / réseau**

- [ ] Définir les cas d’utilisation : connexion, demande de réservation, réponse, libération et état de la ressource.
- [ ] Concevoir l’architecture client/serveur TCP et le format des messages.
- [ ] Définir la gestion des threads, des erreurs réseau et de l’arrêt propre.
- [ ] Proposer l’intégration de l’horodatage et de l’exclusion mutuelle au serveur.

**A/B — revue de conception**

- [ ] Valider diagrammes, protocoles, responsabilités et limites du prototype.
- [ ] Ajouter les décisions et hypothèses dans `docs/REPORT_OUTLINE.md` (ou documents liés).

## Étape 2 — Partie 1 : simulateur multithread

**Étudiant·e A — implémentation**

- [ ] Créer l’abstraction de processus simulé et l’interface d’événements/messages.
- [ ] Implémenter l’horloge de Lamport (événement local, envoi, réception).
- [ ] Implémenter l’horloge vectorielle et la comparaison de causalité.
- [ ] Implémenter le snapshot de Chandy–Lamport et enregistrer l’état des canaux.
- [ ] Produire des journaux lisibles avec identifiant de processus, événement et horodatage.

**Étudiant·e B — scénarios / validation**

- [ ] Construire des scénarios reproductibles avec plusieurs threads/processus simulés.
- [ ] Tester ordre causal, événements concurrents, réception d’un message et cohérence d’une coupure.
- [ ] Ajouter des tests unitaires et corriger les problèmes remontés par A.

**A/B**

- [ ] Revue croisée de chaque algorithme par rapport à sa définition dans le rapport.
- [ ] Exécuter les tests plusieurs fois et documenter toute nondéterminisme attendu.

## Étape 3 — Partie 2 : application distribuée Java

**Étudiant·e B — réseau / application**

- [ ] Implémenter le serveur TCP acceptant plusieurs connexions.
- [ ] Implémenter un traitement concurrent sûr des clients (pool de threads ou thread par client).
- [ ] Implémenter le client console et le protocole de messages.
- [ ] Implémenter le cycle de vie de réservation et la libération de la ressource.
- [ ] Traiter les déconnexions, messages invalides, conflits et arrêt propre.

**Étudiant·e A — coordination**

- [ ] Implémenter Ricart–Agrawala (REQUEST/REPLY) ou l’algorithme d’exclusion mutuelle explicitement retenu en cours.
- [ ] Si un message RELEASE est requis, documenter et implémenter la variante exacte sans la confondre avec Ricart–Agrawala.
- [ ] Concevoir une démonstration d’interblocage et sa détection ; préciser si Chandy–Misra–Haas ou un graphe d’attente est utilisé.
- [ ] Intégrer l’horloge logique retenue aux événements et journaux de l’application.

**A/B — intégration**

- [ ] Relier les composants et documenter le protocole de bout en bout.
- [ ] Tester plusieurs clients simultanés demandant la même ressource.
- [ ] Vérifier l’absence d’accès concurrent à la ressource protégée.
- [ ] Comparer l’ordre observé et l’ordre logique des événements.
- [ ] Ajouter tests d’intégration et instructions de lancement local.

## Étape 4 — expérimentation et qualité (A/B)

- [ ] Définir les configurations de tests (nombre de clients, retards simulés, panne/déconnexion).
- [ ] Collecter des résultats reproductibles : logs, captures et mesures simples.
- [ ] Documenter les limites : serveur central, tolérance aux pannes, horloges, sécurité réseau.
- [ ] Vérifier `mvn clean test` et `mvn package` depuis un clone propre.
- [ ] Relire les noms, commentaires, formatage et messages d’erreur.

## Étape 5 — rapport (minimum 10 pages)

**Étudiant·e A**

- [ ] Rédiger analyse du problème, notions de temps distribué, horloges et snapshots.
- [ ] Expliquer l’exclusion mutuelle et la détection d’interblocage, avec hypothèses et limites.

**Étudiant·e B**

- [ ] Rédiger architecture, choix client/serveur, sockets, threads et protocole applicatif.
- [ ] Ajouter installation, scénarios de démonstration et résultats de tests.

**A/B**

- [ ] Fusionner les sections, harmoniser les figures et ajouter références bibliographiques.
- [ ] Vérifier un minimum de 10 pages hors couverture si les consignes locales l’exigent.
- [ ] Faire une relecture finale et exporter en PDF.
- [ ] Envoyer le rapport à `mohamedanis.mastouri@enicar.ucar.tn` avant l’échéance communiquée par l’enseignant.

## Étape 6 — présentation (5 à 7 minutes)

- [ ] Préparer un support concis : problème, architecture, algorithmes, démonstration, résultats et conclusion.
- [ ] Répartir la prise de parole entre les deux membres.
- [ ] Répéter et chronométrer entre 5 et 7 minutes.
- [ ] Préparer une démo de secours (captures/logs) en cas de problème réseau.

## Critères de fin (Definition of Done)

- [ ] Le projet compile et les tests passent sur un clone propre.
- [ ] Un scénario de simulateur démontre les algorithmes demandés.
- [ ] Plusieurs clients peuvent interagir sans accès concurrent incohérent à une ressource.
- [ ] Les algorithmes, hypothèses et limites sont expliqués dans le rapport.
- [ ] Le rapport fait au moins 10 pages et la présentation dure de 5 à 7 minutes.
- [ ] Chaque membre a relu et peut expliquer les deux parties du projet.
