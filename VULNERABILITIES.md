# Inventaire des défauts volontaires

**Application volontairement vulnérable ; laboratoire local uniquement.**
Les références CVE des bibliothèques sont des hypothèses à confirmer par un
scan et par l'analyse des conditions d'exploitation. Une version présente
n'implique pas nécessairement qu'un chemin de code exploitable existe.

## Situation par version

- **`v0-vulnerable`** : première version, sans comptes ni authentification.
  Aucun défaut n'y est corrigé.
- **`main`** : ajoute les comptes, les rôles et les JWT, donc trois défauts
  qui n'existent pas dans le tag (VULN-17 à 19). Les parties 6 et 8 y ont
  corrigé une dépendance et les conteneurs.

| Défaut | `v0-vulnerable` | `main` |
| --- | --- | --- |
| VULN-01 à 03, 05 à 08, 10, 11, 13 à 15 | présent | présent |
| VULN-04 | présent, avec `commons-text` 1.9 | **réduit** : la version 1.10.0 désactive par défaut les lookups dangereux, mais la route accepte toujours un texte libre |
| VULN-09 | clé présente, non utilisée | clé utilisée pour signer les JWT |
| VULN-12 | clé dans le dépôt et dans l'image | clé dans le dépôt, **absente de l'image** |
| VULN-17 à 19 | sans objet : aucun compte | présent |
| VULN-DEP-01 | 1.9 | **corrigé** : 1.10.0 (partie 6) |
| VULN-DEP-02 à 07 | présent | présent |
| VULN-DOCKER-01 et 02 | présent | **corrigé** (partie 8) |
| VULN-DOCKER-03 | présent | **corrigé** (partie 8), sauf le `HEALTHCHECK` (gravité LOW) |
| VULN-DOCKER-04 | présent | **corrigé en partie** : PostgreSQL 17 épinglé, mot de passe fictif toujours en clair |

Un correctif de VULN-01, 02, 03, 07, 13 et 17 a été testé sur une copie du
projet. Il n'est **pas fusionné**, pour garder l'état « avant correction ».
Le numéro VULN-16 n'a jamais été attribué.

Sauf mention contraire, les fichiers cités ci-dessous sont ceux de `main`.
`LabController.java`, `TaskController.java`, `AdminTaskController.java` et
`LabErrorHandler.java` se trouvent sous
`backend/src/main/java/ma/enset/taskslab/controller/` ; `LabJwtSecret.java`,
`JwtService.java` et `SecurityConfig.java` sous
`backend/src/main/java/ma/enset/taskslab/config/`. Dans le tag, tout le
front tient dans `frontend/src/main.jsx`.

## Code et configuration

- **VULN-01** — `LabController.java`, recherche SQL : injection SQL,
  **CWE-89**. Détection : Semgrep ; **chemin exploitable** depuis l'entrée
  `term`. Prévu : paramétrer la requête.
- **VULN-02** — `LabController.java`, diagnostic : injection de commande,
  **CWE-78**. Détection : Semgrep ; **chemin exploitable** depuis `host`,
  sans effet dans l'image actuelle, qui n'a plus de shell. Prévu : supprimer
  le shell et autoriser uniquement des diagnostics prédéfinis.
- **VULN-03** — `LabController.java`, téléchargement : traversée de répertoire,
  **CWE-22**. Détection : Semgrep ; **chemin exploitable** depuis `name`.
  Prévu : normaliser le chemin puis vérifier son appartenance au répertoire
  autorisé.
- **VULN-04** — `LabController.java`, interpolation : lookups non fiables,
  **CWE-917**. Détection : Trivy signale la bibliothèque
  (**CVE-2022-42889**), aucune règle ne signale l'appel ; **chemin exposé**
  par `value`. Prévu : limiter la route aux substitutions utiles.
- **VULN-05** — `TaskController.java` et `AdminTaskController.java`,
  création/modification : absence de validation des champs de tâche,
  **CWE-20**. Détection : revue de code et test d'intégration ; **chemin
  exposé**, le type et la taille des champs ne sont pas contrôlés. Prévu :
  DTO validés.
- **VULN-06** — `TaskController.java` (`@CrossOrigin`) et
  `SecurityConfig.java` : CORS permissif, **CWE-942**. Détection : revue de
  configuration ; **configuration active**. Prévu : liste d'origines
  autorisées.
- **VULN-07** — `LabController.java`, hachage et journalisation : MD5
  (**CWE-327**) et mot de passe en logs (**CWE-532**). Détection : Semgrep
  pour MD5, revue de code pour la journalisation ; **chemin exposé**.
  Prévu : supprimer la route, ne pas journaliser les secrets, utiliser un
  algorithme dédié aux mots de passe si nécessaire.
- **VULN-08** — `LabErrorHandler.java`, traces HTTP : divulgation
  d'informations, **CWE-209**. Détection : revue de code ;
  **configuration active**. Prévu : erreur générique côté client, traces
  uniquement dans les journaux protégés.
- **VULN-09** — `LabJwtSecret.java` et `JwtService.java` : clé de signature
  JWT fictive codée en dur, **CWE-798 / CWE-321**. Détection : Gitleaks ;
  **utilisée réellement sur `main` pour signer et vérifier les jetons
  HS256**. Prévu : retirer la constante et utiliser un gestionnaire de
  secrets avec rotation.
- **VULN-10** — `application.properties`, `docker-compose.yml` : secrets DB,
  API et admin fictifs en clair, **CWE-798**. Détection : Gitleaks ;
  **présents** dans les fichiers et dans le JAR (le mot de passe admin
  seulement sur `main`). Prévu : injection à l'exécution depuis un magasin
  de secrets.
- **VULN-11** — `application.properties` : Actuator exposé entièrement,
  **CWE-200**. Détection : revue de configuration ; **configuration
  active**, publique dans `SecurityConfig.java`. Prévu : limiter
  l'exposition aux endpoints strictement nécessaires.
- **VULN-12** — `frontend/.env`, `frontend/src/api/client.js` : clé fictive dans
  un bundle client, **CWE-200**. Détection : Gitleaks et inspection du
  bundle ; **présente côté navigateur** après un build hors Docker. Prévu :
  ne pas placer de secret dans `VITE_`.
- **VULN-13** — `frontend/src/components/TaskList.jsx` : `dangerouslySetInnerHTML`,
  XSS stockée, **CWE-79**. Détection : Semgrep ; **chemin exposé** depuis la
  description sauvegardée. Prévu : rendu texte React sans HTML non fiable.
- **VULN-14** — `backend/src/main/resources/lab-private.pem` : clé privée
  RSA fictive versionnée, **CWE-321**. Détection : Gitleaks ; **présente
  seulement**, sans usage applicatif. Prévu : retirer de l'historique d'une
  vraie application, révoquer les clés réelles et injecter les clés à
  l'exécution.
- **VULN-15** — commit temporaire d'un token fictif : historique Git,
  **CWE-798**. Détection : Gitleaks avec scan d'historique ; **présent dans
  un ancien commit**. Prévu : rotation/révocation pour un vrai token et
  prévention.
- **VULN-17** — `LabController.java`, recherche sans filtre de propriétaire :
  divulgation de tâches entre comptes, **CWE-639**. Détection : test
  d'intégration et revue de code, aucune règle Semgrep ; **exploitable par
  un utilisateur authentifié** sans rôle admin. Prévu : ajouter une
  condition de propriété dans une requête paramétrée et vérifier
  l'autorisation côté serveur.
- **VULN-18** — `SecurityConfig.java` : JWT transmis sans TLS, CSRF désactivé,
  **CWE-319** pour le transport non chiffré. Détection : revue de
  configuration ; **actif sur loopback seulement**. Prévu : HTTPS, politique
  CORS stricte et gestion des jetons adaptée au déploiement.
- **VULN-19** — `frontend/src/App.jsx`, `JwtService.java` : la déconnexion
  supprime uniquement le JWT de la mémoire du navigateur ; un jeton déjà
  émis reste valide jusqu'à son expiration (une heure), **CWE-613**.
  Détection : test d'intégration et revue ; **actif**. Prévu : mécanisme de
  révocation ou durée plus courte selon les besoins.

Le stockage BCrypt de `LabUser.passwordHash` concerne seulement les comptes
de l'application ; il ne corrige pas VULN-07 (`/api/hash`).

## Dépendances (versions intentionnelles, non malveillantes)

Trivy signale les sept dépendances ci-dessous.

- **VULN-DEP-01** — `backend/pom.xml`, `commons-text:1.9`,
  **CVE-2022-42889** ; **utilisée** via l'interpolateur VULN-04.
  **Corrigé sur `main`** : version 1.10.0.
- **VULN-DEP-02** — `backend/pom.xml`, `log4j-core:2.14.1` et propriété
  `log4j2.version`, **CVE-2021-44228** ; **dépendance présente mais
  aucune utilisation explicite du core par le code**. Le pont SLF4J et l'API
  Log4j 2.25.3 ont été ajoutés séparément pour permettre à Boot 4 de démarrer
  malgré l'ancien core présent. Ne pas affirmer que l'exploitation Log4Shell
  a été prouvée. Prévu : supprimer si inutile et mettre à jour la gestion
  de version.
- **VULN-DEP-03** — `backend/pom.xml`, `commons-collections:3.2.1`,
  sérialisation risquée, **CWE-502** ; **présente mais aucune
  désérialisation dans le code**. Prévu : supprimer.
- **VULN-DEP-04** — `backend/pom.xml`, `postgresql:42.7.1`,
  **CVE-2024-1597** ; **pilote utilisé**, mais le mode `SIMPLE` exigé par
  l'avis n'est pas configuré. Prévu : mettre à jour le pilote.
- **VULN-DEP-05** — `frontend/package.json`, `axios:1.7.3` : 35 avis au scan
  du 29 décembre 2026 ; **bibliothèque importée et utilisée** pour l'API,
  exploitabilité à évaluer avis par avis. Prévu : version maintenue.
- **VULN-DEP-06** — `frontend/package.json`, `lodash:4.17.15`,
  **CVE-2021-23337** ; **bibliothèque utilisée pour `orderBy`**, pas pour
  `template`, que vise l'avis. Prévu : version corrigée.
- **VULN-DEP-07** — `frontend/package.json`, `vite:6.4.1`,
  **CVE-2026-140097**, critique et présente au catalogue CISA KEV depuis le
  11 décembre 2026 ; **dépendance de build/dev**, absente du conteneur nginx
  de service. Prévu : passer à la version 6.4.6.

Pour l'analyse SCA du front, scanner `frontend/package-lock.json` ou le
répertoire source : les paquets npm du build ne sont pas tous présents
individuellement dans l'image nginx finale. Les priorités sont expliquées
dans [`docs/sca-trivy.md`](docs/sca-trivy.md).

## Conteneurs

Ces quatre défauts décrivent les fichiers du tag `v0-vulnerable`. Trivy les
signale.

- **VULN-DOCKER-01** — `backend/Dockerfile` : build mono-étape, root,
  `COPY . .` et absence de `.dockerignore`, **CWE-250** pour root.
  **Corrigé sur `main`** : étapes séparées, UID 65532, contexte réduit.
- **VULN-DOCKER-02** — `backend/Dockerfile` : secret fictif `ENV` dans une
  couche, **CWE-312**. **Corrigé sur `main`** : variable supprimée. Un vrai
  secret devrait être injecté à l'exécution, sans persistance dans l'image.
- **VULN-DOCKER-03** — `frontend/Dockerfile` : vieilles images `node:18`
  et `nginx:1.18.0`, service root, pas de `HEALTHCHECK`, **CWE-250** pour
  root. **Corrigé sur `main`** : images maintenues et épinglées, UID 101.
  Le `HEALTHCHECK` reste absent.
- **VULN-DOCKER-04** — `docker-compose.yml` : `postgres:13.0` et mot de
  passe fictif en clair. **Corrigé en partie sur `main`** : PostgreSQL 17
  épinglé. Le mot de passe reste en clair, voir VULN-10.

Détails et mesures dans
[`docs/container-security.md`](docs/container-security.md). Toute nouvelle
comparaison doit conserver le résultat brut du scan et les conditions
d'exploitation, sans inventer de preuve.
