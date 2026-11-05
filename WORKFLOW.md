# Workflow de l’équipe (2 personnes)

## Rôles

- **Étudiant·e A — temps distribué et coordination :** horloges, coupures/snapshots, exclusion mutuelle, détection d’interblocage et tests d’algorithmes.
- **Étudiant·e B — application et communication :** sockets, protocole, serveur/client, concurrence côté serveur et tests d’intégration.
- **Décisions communes :** choix du domaine, conception, intégration, rapport final et présentation.

Les rôles répartissent le premier effort, pas la propriété exclusive du code. Chaque fonctionnalité doit être revue par le binôme.

## Cycle de travail pour chaque fonctionnalité

1. **Choisir** une tâche ouverte dans `TODO.md` et vérifier ses dépendances.
2. **Définir** un résultat vérifiable et, si utile, un test avant l’implémentation.
3. **Créer une branche** à partir de `main`, par exemple `feat/vector-clocks` ou `feat/tcp-server`.
4. **Implémenter petit à petit**, en gardant `main` compilable.
5. **Valider localement** avec `mvn clean test` et `mvn package`.
6. **Committer** avec un message descriptif, par exemple `feat: add vector clock comparison`.
7. **Ouvrir une Pull Request** et demander une revue à l’autre membre.
8. **Corriger, fusionner**, puis mettre à jour `TODO.md` et supprimer la branche fusionnée.

## Règles d’intégration

- Une seule fonctionnalité cohérente par branche/PR ; éviter les changements mélangés.
- Ne pas pousser directement sur `main` sauf accord explicite du binôme.
- La personne qui n’a pas écrit le code vérifie la logique, les tests et les hypothèses d’algorithme.
- En cas de conflit, discuter du comportement attendu, résoudre sur la branche de fonctionnalité et relancer les tests.
- Pas de dépendance externe sans justification dans le README ou le rapport.
- Ne jamais committer des mots de passe, clés, données personnelles ou fichiers générés (`target/`).

## Rythme suggéré

- Début de séance : choisir 1 à 3 tâches réalistes et attribuer un responsable.
- Fin de séance : noter ce qui est terminé, ce qui bloque et la prochaine étape dans `TODO.md`.
- À chaque jalon : faire une démonstration de 2–3 minutes au binôme et sauvegarder les logs/captures utiles au rapport.

## Ordre des jalons

1. Cadrage et conception approuvée.
2. Simulateur de temps/synchronisation démontré et testé.
3. Serveur et clients concurrents opérationnels.
4. Intégration d’une stratégie de synchronisation/exclusion mutuelle.
5. Tests, résultats et limites documentés.
6. Rapport d’au moins 10 pages finalisé puis envoyé par l’équipe.
7. Présentation de 5 à 7 minutes répétée et prête.
