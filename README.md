# Projet de systèmes distribués en Java

> **Projet en binôme — dépôt de travail**

Ce dépôt organise les deux parties du sujet : (1) simuler des algorithmes distribués de temps, de snapshot et de coordination avec des threads ; (2) construire une application distribuée Java utilisant des sockets et un modèle client/serveur. Le projet est conçu pour intégrer les algorithmes étudiés à une application cohérente.

## Sujet et livrables

- **Partie 1 :** simulateur d’algorithmes distribués de gestion du temps et de synchronisation utilisant des threads.
- **Partie 2 :** application distribuée en Java, sur un domaine à définir, avec sockets et threads (ou un middleware tel que RMI).
- **Rapport :** au minimum 10 pages couvrant l’analyse, la conception et la réalisation. Destinataire indiqué dans le sujet : `mohamedanis.mastouri@enicar.ucar.tn`.
- **Présentation :** 5 à 7 minutes.

L’envoi du rapport et la présentation sont des tâches à effectuer par l’équipe ; ce dépôt ne les envoie pas automatiquement.

## Domaine retenu pour le prototype

**Réservation et partage de ressources de laboratoire** (par exemple, réserver un équipement ou une salle). Plusieurs clients demandent l’accès à une ressource partagée ; le serveur coordonne les requêtes et journalise les événements. Ce domaine permet de mettre en évidence l’ordre logique des événements, l’exclusion mutuelle et les accès concurrents.

Cette proposition est un choix de départ à valider avec l’enseignant et à adapter si nécessaire.

## Algorithmes à étudier

1. **Horloges logiques de Lamport** : horodatage des événements et ordre causal partiel.
2. **Horloges vectorielles** : détection de causalité et d’événements concurrents.
3. **Coupure cohérente et snapshot de Chandy–Lamport** : capture distribuée de l’état global et des messages en transit.
4. **Exclusion mutuelle distribuée de Ricart–Agrawala** : messages `REQUEST` et `REPLY` ordonnés par horodatage ; les réponses différées servent de mécanisme de libération. Il ne faut pas confondre cet algorithme avec un protocole à message explicite `RELEASE`.
5. **Interblocages distribués** : détection et démonstration (par exemple, graphe d’attente et/ou algorithme de détection de Chandy–Misra–Haas, à préciser dans le rapport).

> Le sujet mentionne également les messages `REQUEST` / `RELEASE` associés à « Chandy ». L’équipe doit préciser la variante exacte vue en cours. Ne pas présenter ces messages comme Ricart–Agrawala sans vérifier le protocole enseigné.

## Architecture visée

- **Module `simulator`** : processus simulés par des threads, horloges/logs locaux et scénarios reproductibles.
- **Module `server`** : serveur TCP acceptant plusieurs clients, avec un thread par client ou un pool de threads.
- **Module `client`** : client console envoyant des commandes de réservation et affichant les événements.
- **Protocole applicatif** : messages simples documentés (JSON ou format texte délimité), identifiant client, ressource, type de message et horodatage logique lorsque pertinent.
- **Coordination** : intégrer l’algorithme de synchronisation/exclusion mutuelle retenu et rendre les courses visibles dans les journaux.

Pour garder un prototype réalisable, commencer avec un serveur central et plusieurs clients ; le simulateur de la première partie reste distinct avant une intégration ciblée.

## Structure du dépôt

```text
.
├── README.md
├── TODO.md
├── WORKFLOW.md
├── pom.xml
├── .gitignore
├── docs/
│   └── REPORT_OUTLINE.md
└── src/
    ├── main/java/edu/enicar/distributed/
    │   └── App.java
    └── test/java/edu/enicar/distributed/
        └── AppTest.java
```

## Prérequis et lancement

- JDK 17 ou plus récent
- Maven 3.8+

```bash
mvn test
mvn package
java -jar target/distributed-systems-java-1.0-SNAPSHOT.jar
```

`App.java` est uniquement un point d’entrée de départ ; les algorithmes et le serveur/client restent à réaliser selon `TODO.md`.

## Équipe

Remplacer « Étudiant·e A » et « Étudiant·e B » dans `TODO.md` par les noms des deux membres. Répartir le travail par responsabilité, mais faire une revue croisée des parties et valider ensemble l’intégration.

## Git

Créer une branche par fonctionnalité, utiliser des commits courts et explicites, puis ouvrir une Pull Request vers `main` pour revue par l’autre membre. Aucun remote GitHub n’est configuré dans ce dépôt ; ajoutez celui de votre équipe si nécessaire :

```bash
git remote add origin <URL_DU_DEPOT>
```
