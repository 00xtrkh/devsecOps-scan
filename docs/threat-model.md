# Partie 2 — Analyse des menaces (Tasks Lab)

> **Périmètre : laboratoire DevSecOps volontairement vulnérable, local uniquement.**
> Ne pas déployer sur Internet, ne pas y saisir de vrais identifiants ou données.
> Ce document décrit les risques et les contrôles **à prévoir** ; il ne corrige
> aucune des failles pédagogiques de `VULNERABILITIES.md`.

## 1. Périmètre et hypothèses

- État actuel : dépôt Git hébergé sur GitHub, API Spring Boot/Java 17 avec Maven,
  React/Vite avec npm, PostgreSQL, tests JUnit, Dockerfiles et Docker Compose.
  Les artefacts construits localement sont notamment un JAR backend et des
  images Docker. Depuis la partie 3, un workflow GitHub Actions de build/test
  figure dans le dépôt, **sans déploiement ni publication d'image**.
  Ses exécutions distantes restent à vérifier après push (`docs/ci-pipeline.md`).
- Accès à l'application : navigateur → API JWT → base PostgreSQL. Les comptes
  de test sont fictifs. Le front garde le jeton en mémoire ; le serveur vérifie
  sa signature avec `LabJwtSecret.SECRET` puis lit le rôle en base.
- Compose publie le front, l'API et PostgreSQL sur `127.0.0.1` côté hôte.
  L'API écoute `0.0.0.0` **dans** son conteneur. Le binding local réduit
  l'exposition réseau, sans supprimer les failles ni protéger d'un autre
  processus ou utilisateur sur la machine.
- Acteurs envisagés : contributeur ou PR non fiable, compte GitHub compromis,
  mainteneur inattentif, fournisseur de paquet/action/image compromis,
  processus local malveillant, utilisateur authentifié du labo. On ne suppose
  **pas** qu'une attaque sur GitHub, Maven Central, npm ou Docker Hub ait eu lieu.
- Hors périmètre de ce document : déploiement de production, Kubernetes et
  preuves d'exploitation de CVE. Une version vulnérable détectée ne prouve
  pas que le chemin d'exploitation est utilisé.

## 2. Processus de développement et de livraison

```text
Développeur (poste local)
  │ commits / PR / revue
  ▼
Dépôt GitHub : source, pom.xml, package-lock.json, Dockerfiles, historique Git
  │ checkout (workflow présent, exécution distante non vérifiée ici)
  ▼
Runner GitHub Actions ── téléchargements ──► Maven Central / registre npm
  │  tests JUnit, build Maven, npm ci --ignore-scripts ; Semgrep (rapport)
  │
  ├──► JAR backend (push main seulement) ──► artefact Actions 7 jours
  ├──► bundle React (vérification de build seulement)
  │
  └──► construction Docker / registre (futurs)
             │
             ▼
      Vérification de provenance puis livraison (futures)

Aujourd'hui : build manuel ou docker compose up --build sur poste local
              → conteneurs API / front / PostgreSQL sur loopback.
```

Les images de base `maven:3.8.6-eclipse-temurin-17`, `node:18`,
`nginx:1.18.0` et `postgres:13.0` proviennent d'un registre externe. Leurs
tags sont mutables ; une image qui porte le même tag peut changer. Le
`backend/Dockerfile` construit le JAR dans une image mono-étape qui conserve
le contexte copié et une variable `ENV` fictive. Le front installe ses
dépendances avec `npm ci --ignore-scripts`, ce qui limite les scripts
d'installation mais ne garantit ni l'innocuité des paquets ni celle du build.

## 3. Actifs sensibles et objectifs

- **Intégrité du dépôt** : code, tests, `pom.xml`, `frontend/package-lock.json`,
  Maven Wrapper et Dockerfiles. Une modification malveillante peut contaminer
  tous les builds ultérieurs.
- **Secrets et identifiants** : clé JWT, mot de passe admin et DB, jetons de
  session, future identité de publication/jeton CI. Les valeurs déjà présentes
  dans le dépôt et l'historique sont **fictives** mais illustrent une fuite ;
  `frontend/.env` aboutit au bundle navigateur et ne doit pas contenir de
  secret réel.
- **Données et autorisations** : comptes, hachages BCrypt et tâches dans
  PostgreSQL ; confidentialité des tâches par utilisateur et séparation
  `USER` / `ADMIN`.
- **Chaîne de build** : code des dépendances Maven/npm, outils et images de
  base, runner et cache de build. Objectif : exécuter uniquement des entrées
  et outils attendus avec les privilèges minimaux.
- **JAR, bundle, images et métadonnées** : intégrité, origine vérifiable,
  association au commit testé, SBOM et résultats de scans. Un nom, un tag
  ou un simple SHA-256 publié à côté d'un artefact ne suffisent pas à
  prouver son origine si les deux peuvent être remplacés ensemble.

## 4. Frontières de confiance et surfaces d'attaque

1. **Poste / contributeur → GitHub** : commits, branches et PR. Contrôle
   d'accès au dépôt, revue, règles de branche et historique sont déterminants.
   Leur configuration distante n'a **pas** été auditée ici.
2. **GitHub / PR → runner CI** : une contribution non fiable devient du code
   exécutable pendant tests et packaging. Le workflow actuel ne donne ni
   secrets ni droits d'écriture aux PR ; la construction Docker en CI et les
   jobs privilégiés restent des scénarios futurs.
3. **Runner → services externes** : résolution Maven/npm, téléchargement des
   actions GitHub et images de base, caches éventuels. Lockfiles et versions
   réduisent la dérive mais ne remplacent pas la vérification de provenance.
4. **Runner / builder → artefact Actions / registre et destinataire** :
   upload du JAR après push sur `main` ; les images, jetons de publication et
   la livraison restent futurs. Il faut vérifier ce qui est **consommé**,
   pas seulement ce qui a été produit.
5. **Navigateur / utilisateur → API → DB** *(actuel)* : JWT dans HTTP sans TLS,
   entrées de recherche et descriptions de tâche, endpoints `/api/admin/**`,
   accès SQL et exécution de commandes. La politique de rôle sur les routes
   admin ne rend pas sûres les routes expérimentales.
6. **Hôte local → réseau Docker interne** : Compose n'expose les ports qu'en
   loopback côté hôte ; les services communiquent sur le réseau Compose.
   Un autre processus local peut tout de même accéder aux ports publiés.

## 5. Matrice STRIDE des menaces

Priorisation qualitative : **P0** = impact élevé et chemin actuellement
exposé, ou garde-fou indispensable *avant* d'activer la CI ; **P1** = risque
significatif à contrôler dans les prochaines parties ; **P2** = à surveiller
ou à documenter. « Actuel » indique un risque de ce dépôt, « Futur »
un scénario de livraison non encore déployé. Certains contrôles de CI
initiaux existent maintenant ; les autres sont **proposés, pas mis en œuvre**.

| ID | Composant / frontière | STRIDE, scénario et impact | État / priorité | Contrôle prioritaire et preuve attendue |
| --- | --- | --- | --- | --- |
| T01 | Dépôt Git / PR | **T**ampering, **E**levation : compte compromis ou PR fusionnée sans revue modifie le code, les tests ou le pipeline et produit un build malveillant. | Risque actuel ; P0 avant CI | Protéger `main`, revue obligatoire et contrôles requis ; vérifier la configuration du dépôt et l'historique des revues. |
| T02 | Secrets / historique Git | **I**nformation disclosure, **S**poofing : secret codé en dur ou jeton commité permet de signer des JWT ou d'usurper une identité si une vraie valeur était utilisée. `LabJwtSecret` signe déjà les jetons du labo. | Actuel, valeurs fictives ; P0 si vraie donnée | Gitleaks sur commits/PR **et historique**, révocation/rotation de tout vrai secret exposé, injection de secrets au runtime ; rapport et test de rotation. |
| T03 | Source / API / DB | **T**ampering, **I**nformation disclosure, **E**levation : SQL concaténé dans la recherche permet une injection et l'absence de filtre de propriétaire révèle des tâches entre comptes. | Actuel ; P0 | Requêtes paramétrées et contrôle d'appartenance serveur ; tests avec deux comptes. Préserver la faille dans le scénario « avant correction ». Voir VULN-01 et VULN-17. |
| T04 | Source / navigateur / API | **I**nformation disclosure, **E**levation : XSS stockée via la description HTML peut agir dans la session du navigateur ou intercepter des requêtes authentifiées ; une commande système ou une traversée de chemin peuvent exposer l'hôte du labo. | Actuel ; P0 | SAST (Semgrep), rendu texte/validation, suppression du shell et confinement des chemins ; tests négatifs. Voir VULN-02/03/13. |
| T05 | Dépendances Maven/npm | **T**ampering, **E**levation : paquet compromis ou version vulnérable exécutée au build ou dans l'API ; les conditions réelles des CVE varient. | Actuel ; P1 | SCA sur `pom.xml` et `package-lock.json`, revue des versions/transitives et de l'exploitabilité, mises à jour contrôlées ; rapports Trivy/npm et décision motivée. |
| T06 | Pipeline / PR non fiable | **E**levation, **I**nformation disclosure : un futur `pull_request_target`, script de build ou action non fiable pourrait exécuter une PR avec secrets ou `GITHUB_TOKEN` en écriture. | Risque de régression ; P0 | Workflow actuel en `pull_request`, sans secrets, `contents: read`, sans JAR/image sur PR (résumé Semgrep seulement) ; maintenir cette séparation et vérifier sur un run réel. |
| T07 | Actions, wrapper et environnement de build | **T**ampering, **S**poofing : action tierce ou image/tag mutable substitué, wrapper altéré ou cache empoisonné change le résultat d'un build. | Actuel en build local et CI ; P1 | Actions officielles déjà épinglées par SHA ; vérifier fournisseurs, wrapper et caches, images par digest et runner à privilèges réduits ; manifeste de versions/digests. |
| T08 | Docker / image | **E**levation, **I**nformation disclosure : build mono-étape/root et `COPY . .` conservent des fichiers et un faux secret dans l'image ; bases anciennes augmentent l'exposition. | Actuel ; P1 | Scan image/config, `.dockerignore`, multi-stage, utilisateur non privilégié et secrets hors couches ; inspection des couches et scan Trivy. Voir VULN-DOCKER-01/04. |
| T09 | Artefact JAR / image / livraison | **T**ampering, **S**poofing : remplacement d'un artefact ou d'un tag après tests, sans preuve vérifiable de provenance, fait consommer un binaire différent. | JAR Actions sans attestation ; livraison future ; P1 | Checksum présent mais insuffisant ; produire SBOM et attestation/signature liées au commit, puis vérifier signature, identité et digest **avant déploiement**. |
| T10 | Journaux, résultats et responsabilités | **R**epudiation : changements de rôles, build, publication ou remplacement non attribuables ; journaux incomplets ou manipulables empêchent l'enquête. | Actuel pour l'app ; futur pour CI ; P2 | Conserver revues Git, traces des runs et publications, journal d'audit sans secrets avec rétention/contrôle d'accès ; exercice de traçabilité commit → artefact. |
| T11 | Build et dépendances externes | **D**enial of service : indisponibilité/abus d'un registre, épuisement du runner ou paquet trop coûteux bloque tests et livraison. | Actuel en local et CI ; P2 | Timeouts CI présents ; compléter par quotas, surveillance des échecs et procédure de reprise ; essai d'un build en panne de registre. |

**STRIDE** : S = usurpation, T = altération, R = répudiation,
I = divulgation, D = déni de service, E = élévation de privilèges.
Cette matrice décrit des scénarios de risque, pas des incidents observés.

## 6. Contrôles à prioriser et critères de vérification

1. **CI initiale (P0)** : droits `contents: read`, PR sans secrets ni upload,
   actions épinglées par SHA complet dans le workflow. **À faire côté GitHub** :
   protéger la branche, exiger les revues et contrôles ; vérifier les règles
   du dépôt et les runs réels avant d'ajouter tout job privilégié.
2. **Contrôles de sécurité suivants (P1)** : le pipeline compile et teste
   le JAR, construit le front via `npm ci --ignore-scripts` et exécute
   Semgrep en mode rapport. Ajouter Gitleaks et SCA Maven/npm, puis
   scanner Dockerfiles et images.
   Conserver les rapports,
   distinguer détection, chemin exposé et exploitation démontrée ; bloquer
   selon une politique documentée (le labo sert d'abord de baseline).
3. **Avant toute livraison (P1)** : produire SBOM et métadonnées de build,
   publier sous digest immuable, attester/signer la provenance, vérifier côté
   consommateur l'identité du producteur et le digest. Faire un test négatif
   en remplaçant un artefact fictif pour confirmer le refus.
4. **Pour une application réelle, hors baseline du labo (P0/P1)** : retirer
   les secrets du code et de l'historique avec rotation, corriger SQLi/contrôle
   d'accès/XSS et autres défauts listés dans `VULNERABILITIES.md`, activer TLS
   et limiter la surface Actuator/CORS. Aucun de ces correctifs n'est appliqué
   ici afin de préserver le scénario pédagogique « avant/après ».

**Risque résiduel actuel : élevé** malgré le binding local et la CI initiale,
car les vulnérabilités sont intentionnelles et la chaîne de livraison n'a pas
de preuve de provenance. Les étapes suivantes devront consigner les résultats
de scans, les décisions de traitement et les vérifications effectuées, sans
présenter les contrôles proposés dans ce document comme déjà opérationnels.

Références internes : `README.md`, `VULNERABILITIES.md`,
`backend/pom.xml`, `frontend/package-lock.json`, `backend/Dockerfile`,
`frontend/Dockerfile`, `docker-compose.yml`.
