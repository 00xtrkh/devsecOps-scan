# Tasks Lab — ENSET Mohammedia

> **APPLICATION VULNÉRABLE, LABO UNIQUEMENT.** Ne pas déployer publiquement,
> ne pas utiliser avec des données ou des identifiants réels. Les défauts sont
> intentionnels pour les expérimentations du module DevSecOps.

Cette première partie fournit une application de gestion de tâches : React/Vite,
API REST Spring Boot 4.1.0 (Java 17, Maven Wrapper) et PostgreSQL. H2 sert aux
tests. Inscription, connexion, rôles `USER` et `ADMIN`, tâches privées, recherche
et gestion des utilisateurs sont disponibles. Elle ne contient **aucun workflow
de déploiement** : un pipeline GitHub Actions de build/test et dépôt du JAR
du labo est décrit dans [`docs/ci-pipeline.md`](docs/ci-pipeline.md).

L'analyse des menaces de la chaîne de développement et de livraison
(partie 2) est dans [`docs/threat-model.md`](docs/threat-model.md).
Le contrôle de secrets Gitleaks (partie 5), ses résultats locaux et son
expérience PR sont décrits dans
[`docs/secrets-gitleaks.md`](docs/secrets-gitleaks.md). La CI vérifie les
nouveaux commits sans effacer les défauts fictifs de la baseline.
L'inventaire des dépendances Maven et npm et la priorisation SCA Trivy
(partie 6) sont dans [`docs/sca-trivy.md`](docs/sca-trivy.md).
Les SBOM CycloneDX Java et npm (partie 7), leur analyse Trivy et les
limites d'inventaire sont dans [`docs/sbom.md`](docs/sbom.md).
Le durcissement Docker et la comparaison des scans d'images (partie 8)
sont décrits dans [`docs/container-security.md`](docs/container-security.md).
L'attestation de provenance du JAR et sa vérification (partie 9)
sont décrites dans [`docs/provenance.md`](docs/provenance.md).
La politique de blocage et les cinq expériences de la partie 10
sont documentées dans [`docs/security-gates.md`](docs/security-gates.md).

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
**Attention :** le Compose actuel utilise PostgreSQL 17 ; un ancien volume
de PostgreSQL 13 ne peut pas être réutilisé sans sauvegarde et migration.
Voir [`docs/container-security.md`](docs/container-security.md).

### Utiliser l'application

1. Cliquer sur **Inscrivez-vous** et créer un compte fictif. Une inscription
   reçoit toujours le rôle `USER` ; identifiant de 3 à 32 caractères et mot
   de passe de 8 caractères minimum.
2. Se connecter, créer une tâche, puis la modifier ou la supprimer.
   Un `USER` voit normalement seulement ses tâches.
3. Pour tester le rôle `ADMIN`, se connecter avec `lab-admin` et le mot de
   passe fictif `lab.admin.password` dans
   `backend/src/main/resources/application.properties`. L'admin voit toutes
   les tâches, la liste des comptes et peut changer leur rôle. Il peut aussi
   consulter les statistiques globales, créer une tâche pour un compte et
   réattribuer une tâche existante. Un compte `USER` ne peut pas utiliser ces
   routes d'administration.
4. Le mot de passe sert uniquement à `POST /api/auth/login`. L'API renvoie
   un JWT signé avec `LabJwtSecret.SECRET`, valide une heure. Le front garde le
   jeton en mémoire et l'envoie ensuite dans `Authorization: Bearer ...`.
   Une actualisation de la page demande une nouvelle connexion ; la
   déconnexion côté front ne révoque pas un jeton déjà émis.
   **Ne saisir aucun vrai mot de passe : HTTP n'est pas chiffré sur ce labo.**

Routes : `POST /api/auth/register` et `POST /api/auth/login` (publiques),
`GET /api/auth/me`,
`GET/POST /api/tasks`, `GET/PUT/DELETE /api/tasks/{id}`,
`GET /api/admin/users`, `PUT /api/admin/users/{id}/role`,
`GET /api/admin/overview`, `POST /api/admin/tasks` et
`PUT /api/admin/tasks/{id}/assign` (admin uniquement).
Exemple de connexion et de création via JWT (valeurs fictives uniquement) :

```sh
curl -H 'Content-Type: application/json' \
  -d '{"username":"compte-fictif","password":"mot-de-passe-fictif"}' \
  http://127.0.0.1:8080/api/auth/login
# Copier la valeur "token" de la réponse dans la variable JWT de votre shell.
curl -H "Authorization: Bearer $JWT" \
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
- La variable `VITE_API_KEY` du fichier `.env` a été intégrée au bundle
  initial du labo et n'assure aucune authentification. Le build Docker
  durci exclut `.env` de son contexte et ne l'embarque plus ; ce fichier
  suivi par Git demeure un défaut pédagogique de la baseline.
- Le JWT est signé et vérifié côté backend avec la constante fictive dans
  `backend/src/main/java/ma/enset/taskslab/config/LabJwtSecret.java`.
  Le front ne reçoit **jamais la clé de signature**, seulement un jeton.
  Cette clé codée en dur est une faiblesse pédagogique active.
- Le token fictif du scénario Git est présent dans un commit puis supprimé au
  commit suivant. **Supprimer un fichier d'un commit ultérieur n'efface pas le
  secret de l'historique**. Ne jamais reproduire cette méthode avec une vraie clé.
- Certaines dépendances ne sont que présentes : voir `VULNERABILITIES.md` pour
  ne pas confondre détection d'une version et exploitation réelle.
- Aucun correctif des défauts pédagogiques n'est appliqué dans le tag
  `v0-vulnerable`. Les corrections faites depuis sur `main` sont indiquées
  dans `VULNERABILITIES.md`.

**Historique initial (avant la partie 8) :** les images de base demandées
ont été vérifiées sur Docker Hub avant la création
des Dockerfiles : `maven:3.8.6-eclipse-temurin-17`, `node:18`,
`nginx:1.18.0` et `postgres:13.0`. Leurs tags restent mutables ; l'existence
d'un tag ne garantit pas sa sûreté ou sa disponibilité future. Les images
actuelles sont remplacées et épinglées par digest (voir partie 8).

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
- Hibernate 7 signalait que **PostgreSQL 13 n'était plus une version prise
  en charge** (minimum annoncé : 14). Le fonctionnement CRUD de base avait
  été vérifié avant le passage à PostgreSQL 17 en partie 8.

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

## Extension JWT et découpage du front-end

Le point d'entrée `frontend/src/main.jsx` ne fait que monter `App.jsx`.
`frontend/src/api/client.js` contient les appels HTTP ; les formulaires,
la liste des tâches et la vue admin se trouvent sous `frontend/src/components/`.
Le backend vérifie la signature et l'expiration du JWT, puis lit le rôle
actuel depuis PostgreSQL à chaque requête. L'ancienne connexion HTTP Basic
est supprimée. La constante `LabJwtSecret.SECRET` est désormais réellement
utilisée, tout en restant volontairement exposée dans le code du labo.

Vérifications de cette extension :

- `./mvnw package` et tests dans l'image Java 17 : **11 tests réussis**
  dans chaque environnement.
- `npm ci --ignore-scripts` puis `npm run build` : **réussis**.
- `docker compose up -d --build` : **réussi**. Avec PostgreSQL en local :
  inscription `201`, connexion JWT `200`, requête sans jeton `401`,
  `/api/auth/me` `200`, création de tâche `201`, liste `200`, signature
  altérée `401`, connexion/liste admin `200`, page front `200`, prévol
  navigateur CORS `200`. Les conteneurs ont ensuite été arrêtés.

## Fonctions distinctes USER / ADMIN

- `USER` : créer, consulter, modifier et supprimer ses propres tâches.
- `ADMIN` : consulter et gérer toutes les tâches, choisir un responsable à
  la création, réattribuer une tâche, voir les statistiques (comptes et
  tâches par statut), consulter les comptes et changer leurs rôles.
- Le rôle est vérifié côté backend sur `/api/admin/**` ; masquer un contrôle
  dans le front ne constitue pas une protection.

Vérification de cette extension : **15 tests backend réussis** sur l'hôte et
sous Java 17, JAR et build React réussis. Le build Docker a réussi ; l'API
locale a répondu `200` pour la connexion admin, `GET /api/admin/overview`
et `GET /api/admin/users`, et le front a répondu `200`. La base Compose
était déjà en cours d'exécution ; aucun compte ni tâche n'a été ajouté
pendant cette vérification. Les tests JUnit couvrent la création et la
réattribution par admin, ainsi que le refus `403` pour `USER`.
La recherche vulnérable entre comptes reste intentionnellement inchangée
pour les scénarios « avant correction ».

## Partie 3 : pipeline GitHub Actions

Le workflow [`.github/workflows/ci.yml`](.github/workflows/ci.yml) lance
les tests JUnit et construit le JAR sous Java 17, ainsi que le build React
avec `npm ci --ignore-scripts`. Il s'exécute sur les PR vers `main` et les
push sur `main`. Le JAR et son checksum sont conservés 7 jours comme
artefact **seulement après un push** sur `main`. Il ne déploie rien et
n'utilise pas de secrets. Avec les analyses ajoutées dans les parties 4
à 9, il compte huit jobs.

La branche `main` est protégée : une PR est obligatoire et cinq contrôles
doivent réussir (Java, React, Semgrep, Gitleaks et conteneurs). Aucune
approbation n'est exigée, car toutes les PR viennent d'un seul compte, qui
ne peut pas approuver les siennes. La politique des PR, les permissions du
jeton et les actions épinglées sont détaillées dans
[`docs/ci-pipeline.md`](docs/ci-pipeline.md).

## Partie 4 : analyse statique Semgrep

Les règles locales dans [`.semgrep/rules.yml`](.semgrep/rules.yml) détectent
cinq défauts pédagogiques du backend et du front. Un job GitHub Actions
analyse les PR et les push sur `main`, puis conserve un résumé **sans extrait
de code**. Les résultats existants sont en mode rapport pour préserver la
baseline vulnérable ; une erreur de scan ou de configuration échoue le job.
Un test local sur la branche `lab/semgrep-detection-demo` a détecté un
nouveau défaut puis confirmé sa disparition après correction (**5 → 6 → 5**
résultats). Méthode, limites et preuves :
[`docs/sast-semgrep.md`](docs/sast-semgrep.md).
