# FatigueTracker

Ce que le code ne dit pas :

- Un push sur `main` est déployé sur Render (démo publique), mais seulement si la CI du commit est verte (`autoDeployTrigger: checksPass` dans `render.yaml`). Pousser sur `main` demande l'accord de Yohan.
- Avant de dire qu'un changement est fini : `bash scripts/check.sh` (Docker requis pour `./mvnw verify`, Testcontainers). Montrer la sortie. `./mvnw test` suffit pour une boucle rapide sans Docker.
- Les migrations Flyway (`src/main/resources/db/migration`) s'appliquent à la base Neon de production au démarrage. Une migration ne se modifie jamais une fois poussée, on en ajoute une nouvelle, parce que Flyway refuse de démarrer sur un checksum changé. Toute suppression de colonne ou de données est signalée avant le push, car la CI ne le voit pas.
- Le secret JWT de dev est refusé par défaut. Il n'est autorisé qu'en local et dans les tests (`JWT_ALLOW_DEV_SECRET`). Ne jamais l'activer dans `render.yaml`.
- MongoDB (Atlas) sert à l'archivage best-effort : l'app doit démarrer et répondre sans lui.
