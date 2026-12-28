# Tasks Lab — ENSET Mohammedia

> **APPLICATION VULNÉRABLE, LABO UNIQUEMENT.** Ne pas déployer publiquement,
> ne pas utiliser avec des données ou des identifiants réels. Les défauts sont
> intentionnels pour les expérimentations du module DevSecOps.

Cette première partie fournit une application de gestion de tâches : React/Vite,
API REST Spring Boot 4.1.0 (Java 17, Maven Wrapper) et PostgreSQL. H2 sert aux
tests. Elle ne contient **aucun workflow CI/CD** à ce stade.

## Prérequis

- Docker et Docker Compose pour l'ensemble de l'application.
- Ou Java 17+, Maven Wrapper, Node.js et PostgreSQL pour un lancement séparé.
- Environnement de laboratoire isolé. Tous les ports publiés par Compose
  utilisent `127.0.0.1` côté hôte : front `5173`, API `8080`, DB `5432`.

## Démarrage local

```sh
docker compose up --build
```

Ouvrir `http://127.0.0.1:5173`. L'API est à
`http://127.0.0.1:8080/api/tasks`. Une session locale peut être arrêtée par
`docker compose down` ; les données de démonstration ne sont pas persistées.
Sur une machine partagée, limiter l'accès au compte de laboratoire.

Exemples de routes : `GET/POST /api/tasks`, `GET/PUT/DELETE /api/tasks/{id}`.
Les routes expérimentales `GET /api/tasks/search`, `/api/diagnostic`,
`/api/files`, `/api/template` et `/api/hash` sont volontairement vulnérables.
Ne les exposer à aucun réseau public.

## Construction et tests séparés

```sh
cd backend
./mvnw test
./mvnw package
cd ../frontend
npm ci --ignore-scripts
npm run build
```

Si les commandes backend tournent hors de Docker, la machine doit disposer
d'un JDK compatible ; `pom.xml` compile avec `--release 17`. Pour utiliser
PostgreSQL hors de Compose, démarrer une base `tasklab` locale correspondant
aux paramètres fictifs dans `application.properties`.

Les dépendances npm sont fixées dans `package-lock.json`. Toujours utiliser
`--ignore-scripts` pour l'installation. Les versions vulnérables ne sont pas
des paquets malveillants. Ne pas installer `axios` 1.14.1 ou 0.30.4 ni
`plain-crypto-js`.

## Données et portée de l'expérience

- Les mots de passe, clés API, JWT, token d'historique et paire RSA ont été
  générés pour le labo : **ils ne donnent accès à aucun service réel**.
- La variable `VITE_API_KEY` est intentionnellement intégrée au bundle client ;
  elle n'assure aucune authentification.
- Le token fictif du scénario Git est présent dans un commit puis supprimé au
  commit suivant. **Supprimer un fichier d'un commit ultérieur n'efface pas le
  secret de l'historique**. Ne jamais reproduire cette méthode avec une vraie clé.
- Certaines dépendances ne sont que présentes : voir `VULNERABILITIES.md` pour
  ne pas confondre détection d'une version et exploitation réelle.
- Aucun correctif des défauts pédagogiques n'est appliqué dans le tag
  `v0-vulnerable` ; les changements « après » relèveront d'une étape ultérieure.

Les images de base demandées ont été vérifiées sur Docker Hub avant la création
des Dockerfiles : `maven:3.8.6-eclipse-temurin-17`, `node:18`,
`nginx:1.18.0` et `postgres:13.0`. Leurs tags restent mutables ; l'existence
d'un tag ne garantit pas sa sûreté ou sa disponibilité future.

## Vérifications effectuées lors de la création (28 décembre 2026)

- `./mvnw package` sur l'hôte : **8 tests, 0 échec, 0 erreur ; build réussi**
  (`--release 17`, JDK hôte 21).
- Tests Maven dans `maven:3.8.6-eclipse-temurin-17` :
  **8 tests, 0 échec, 0 erreur ; build réussi**.
- `npm ci --ignore-scripts` puis `npm run build` : **build réussi**.
  `npm audit` a indiqué **2 vulnérabilités high et 1 critical** à la date
  du test ; ce résultat dépend des avis publiés au moment du scan.
- `docker compose up -d --build` : images construites et services démarrés.
  Requêtes locales observées : `GET /api/tasks` → 200,
  `POST /api/tasks` → 201, `GET /api/tasks/search` → 200,
  `GET /api/tasks/{id}` → 200. Le front a répondu `HTTP 200`.
  Les conteneurs ont ensuite été arrêtés avec `docker compose down`.
- Hibernate 7 signale que **PostgreSQL 13 n'est plus une version prise en
  charge** (minimum annoncé : 14). La version 13 reste intentionnelle pour
  ce laboratoire ; le fonctionnement CRUD de base a été vérifié.
