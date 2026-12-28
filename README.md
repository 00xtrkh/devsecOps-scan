# Tasks Lab — ENSET Mohammedia

> **APPLICATION VULNÉRABLE, LABO UNIQUEMENT.** Ne pas déployer publiquement,
> ne pas utiliser avec des données ou des identifiants réels. Les défauts sont
> intentionnels pour les expérimentations du module DevSecOps.

Cette première partie fournit une application de gestion de tâches : React/Vite,
API REST Spring Boot 4.1.0 (Java 17, Maven Wrapper) et PostgreSQL. H2 sert aux
tests. Inscription, connexion, rôles `USER` et `ADMIN`, tâches privées, recherche
et gestion des utilisateurs sont disponibles. Elle ne contient **aucun workflow
CI/CD** à ce stade.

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

### Utiliser l'application

1. Cliquer sur **Inscrivez-vous** et créer un compte fictif. Une inscription
   reçoit toujours le rôle `USER` ; identifiant de 3 à 32 caractères et mot
   de passe de 8 caractères minimum.
2. Se connecter, créer une tâche, puis la modifier ou la supprimer.
   Un `USER` voit normalement seulement ses tâches.
3. Pour tester le rôle `ADMIN`, se connecter avec `lab-admin` et le mot de
   passe fictif `lab.admin.password` dans
   `backend/src/main/resources/application.properties`. L'admin voit toutes
   les tâches, la liste des comptes et peut changer leur rôle.
4. La session front-end conserve les identifiants uniquement en mémoire et
   utilise HTTP Basic à chaque requête. **Ne saisir aucun vrai mot de passe :
   HTTP n'est pas chiffré sur ce labo.**

Routes : `POST /api/auth/register` (publique), `GET /api/auth/me`,
`GET/POST /api/tasks`, `GET/PUT/DELETE /api/tasks/{id}`,
`GET /api/admin/users` et `PUT /api/admin/users/{id}/role` (admin uniquement).
Exemple de création via HTTP Basic :

```sh
curl -u 'compte-fictif:mot-de-passe-fictif' \
  -H 'Content-Type: application/json' \
  -d '{"title":"Essai","description":"Labo","status":"TODO"}' \
  http://127.0.0.1:8080/api/tasks
```

Les routes expérimentales `GET /api/tasks/search`, `/api/diagnostic`,
`/api/files`, `/api/template` et `/api/hash` sont volontairement vulnérables.
Elles exigent un compte, mais cette authentification ne les rend **pas sûres**.
En particulier, la recherche peut retourner les tâches d'autres utilisateurs.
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

## Extension authentification et rôles

Cette extension conserve le tag `v0-vulnerable` comme référence initiale. Le
backend utilise Spring Security et des mots de passe de comptes encodés avec
BCrypt ; la route de démonstration MD5 (`/api/hash`) reste volontairement
vulnérable mais **n'est pas utilisée pour l'authentification**. Les nouvelles
vérifications ont donné les résultats suivants :

- `./mvnw package` sur l'hôte : **10 tests réussis**, JAR construit.
- Tests dans l'image Java 17 : **10 tests réussis**.
- `npm ci --ignore-scripts` et `npm run build` : **réussis**.
- `docker compose up -d --build` : démarrage réussi avec PostgreSQL 13.
  Vérification HTTP locale : inscriptions `201`, création de tâche `201`,
  liste des tâches `200`, accès à une tâche d'un autre compte `404`,
  liste admin `200`, changement de rôle `200`, accès admin après promotion
  `200`, interface front `200`. Le prévol CORS avec en-tête `Authorization`
  a répondu `200`. Les conteneurs ont ensuite été arrêtés.

Ces tests prouvent les parcours fonctionnels ; ils ne valident **pas** la
sécurité de l'application. La recherche non limitée au propriétaire et les
autres défauts de `VULNERABILITIES.md` restent intentionnels.
