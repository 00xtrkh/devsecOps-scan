# Partie 2 — Analyse des menaces (Tasks Lab)

> **Périmètre : laboratoire DevSecOps volontairement vulnérable, local uniquement.**
> Ne pas déployer sur Internet, ne pas y saisir de vrais identifiants ou données.
> Cette analyse a été écrite avant le pipeline, puis mise à jour le
> 30 décembre 2026. La colonne « Situation » de la matrice indique ce qui est
> réellement en place.

## 1. Périmètre et hypothèses

- État actuel : dépôt Git hébergé sur GitHub, API Spring Boot/Java 17 avec Maven,
  React/Vite avec npm, PostgreSQL, tests JUnit, Dockerfiles et Docker Compose.
  Un workflow GitHub Actions de huit jobs compile, teste et analyse le projet,
  puis atteste la provenance du JAR. Il **ne déploie rien et ne publie aucune
  image** (`docs/ci-pipeline.md`).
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
  │ commits / PR
  ▼
Dépôt GitHub : source, pom.xml, package-lock.json, Dockerfiles, historique Git
  │ main protégée : PR obligatoire, cinq contrôles requis
  ▼
Runner GitHub Actions ── téléchargements ──► Maven Central / npm / registres d'images
  │  build et tests, Semgrep, Gitleaks, Trivy, Syft
  │
  ├──► JAR backend (push main seulement) ──► artefact Actions 7 jours
  │      └──► attestation SLSA signée ──► vérification avant usage
  ├──► SBOM CycloneDX et synthèses des scans ──► artefacts Actions 7 jours
  ├──► bundle React (vérification de build seulement)
  └──► images Docker construites et analysées, non publiées

Exécution : docker compose up --build sur poste local
            → conteneurs API / front / PostgreSQL sur loopback.
```

Les images de base (Maven, Java distroless, Node, nginx non privilégié et
PostgreSQL 17) viennent de registres externes. Elles sont épinglées par digest :
déplacer un tag chez le fournisseur ne change plus le build, mais un digest figé
accumule des avis. Le `backend/Dockerfile` construit le JAR dans une étape
séparée ; l'image finale ne contient ni sources, ni Maven, ni variable secrète.
Le JAR embarque en revanche toujours les secrets fictifs de
`application.properties`. Le front installe ses dépendances avec
`npm ci --ignore-scripts`, ce qui limite les scripts d'installation mais ne
garantit ni l'innocuité des paquets ni celle du build.

## 3. Actifs sensibles et objectifs

- **Intégrité du dépôt** : code, tests, `pom.xml`, `frontend/package-lock.json`,
  Maven Wrapper et Dockerfiles. Une modification malveillante peut contaminer
  tous les builds ultérieurs.
- **Secrets et identifiants** : clé JWT, mot de passe admin et DB, jetons de
  session, jeton CI et identité OIDC du job de provenance. Les valeurs déjà
  présentes dans le dépôt et l'historique sont **fictives** mais illustrent une
  fuite ; `frontend/.env` aboutit au bundle d'un build hors Docker et ne doit
  pas contenir de secret réel.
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
   `main` est protégée, mais aucune approbation n'est exigée.
2. **GitHub / PR → runner CI** : une contribution non fiable devient du code
   exécutable pendant les tests, le packaging et la construction des images.
   Le workflow ne donne ni secrets ni droits d'écriture aux PR ; le seul job
   privilégié, la provenance, ne s'exécute que sur `main`.
3. **Runner → services externes** : résolution Maven/npm, téléchargement des
   actions GitHub et images de base, caches éventuels. Lockfiles, versions et
   empreintes réduisent la dérive mais ne remplacent pas la vérification de
   provenance.
4. **Runner / builder → artefact Actions et destinataire** : le JAR est publié
   après un push sur `main`, avec son attestation. Les images ne sont pas
   publiées et rien n'est déployé. Il faut vérifier ce qui est **consommé**,
   pas seulement ce qui a été produit.
5. **Navigateur / utilisateur → API → DB** : JWT dans HTTP sans TLS,
   entrées de recherche et descriptions de tâche, endpoints `/api/admin/**`,
   accès SQL et exécution de commandes. La politique de rôle sur les routes
   admin ne rend pas sûres les routes expérimentales.
6. **Hôte local → réseau Docker interne** : Compose n'expose les ports qu'en
   loopback côté hôte ; les services communiquent sur le réseau Compose.
   Un autre processus local peut tout de même accéder aux ports publiés.

## 5. Matrice STRIDE des menaces

Les priorités sont qualitatives et datent du début du projet : **P0** = impact
élevé et chemin exposé, ou garde-fou indispensable *avant* d'activer la CI ;
**P1** = risque significatif à contrôler ensuite ; **P2** = à surveiller ou à
documenter.

Situation : **intégré** = contrôle en place sur `main` ; **partiel** = en
place, avec une limite connue ; **sur copie** = correctif testé sur une copie
du projet, non fusionné pour garder l'état « avant correction ».

| ID | Composant / frontière | STRIDE, scénario et impact | Priorité | Contrôle | Situation |
| --- | --- | --- | --- | --- | --- |
| T01 | Dépôt Git / PR | **T**ampering, **E**levation : compte compromis ou PR fusionnée sans revue modifie le code, les tests ou le pipeline et produit un build malveillant. | P0 | `main` protégée : PR obligatoire, cinq contrôles requis, suppression et réécriture interdites. | **Partiel** : aucune approbation exigée, et une PR peut modifier le contrôle qui la juge (`docs/security-gates.md`). |
| T02 | Secrets / historique Git | **I**nformation disclosure, **S**poofing : secret codé en dur ou jeton commité permet de signer des JWT ou d'usurper une identité si une vraie valeur était utilisée. `LabJwtSecret` signe déjà les jetons du labo. | P0 | Gitleaks bloquant sur chaque nouveau commit, fusions comprises. Pour un vrai secret : révocation, rotation et injection à l'exécution. | **Partiel** : les valeurs fictives restent dans le code et l'historique. |
| T03 | Source / API / DB | **T**ampering, **I**nformation disclosure, **E**levation : SQL concaténé dans la recherche permet une injection et l'absence de filtre de propriétaire révèle des tâches entre comptes. | P0 | Requêtes paramétrées et contrôle d'appartenance côté serveur, testés avec deux comptes. Semgrep signale la concaténation, pas l'absence de filtre. | **Sur copie**. Voir VULN-01 et VULN-17. |
| T04 | Source / navigateur / API | **I**nformation disclosure, **E**levation : XSS stockée via la description HTML peut agir dans la session du navigateur ou intercepter des requêtes authentifiées ; une commande système ou une traversée de chemin peuvent exposer l'hôte du labo. | P0 | Semgrep signale les trois motifs. Rendu texte, suppression du shell et confinement des chemins. | **Sur copie**. Voir VULN-02/03/13. |
| T05 | Dépendances Maven/npm | **T**ampering, **E**levation : paquet compromis ou version vulnérable exécutée au build ou dans l'API ; les conditions réelles des CVE varient. | P1 | Versions fixées, Trivy sur `pom.xml` et `package-lock.json`, SBOM, priorités motivées (`docs/sca-trivy.md`). | **Partiel** : `commons-text` corrigé, les autres avis sont signalés sans bloquer. |
| T06 | Pipeline / PR non fiable | **E**levation, **I**nformation disclosure : un `pull_request_target`, un script de build ou une action non fiable pourrait exécuter une PR avec secrets ou `GITHUB_TOKEN` en écriture. | P0 | Événement `pull_request`, `contents: read`, aucun secret, aucun JAR publié depuis une PR. Droits de signature réservés au job de provenance. | **Intégré**. |
| T07 | Actions, wrapper et environnement de build | **T**ampering, **S**poofing : action tierce ou image/tag mutable substitué, wrapper altéré ou cache empoisonné change le résultat d'un build. | P1 | Actions épinglées par SHA, images par digest ; Gitleaks, Trivy et Syft vérifiés par SHA-256. | **Partiel** : Semgrep, installé par `pip`, et Maven 3.9.9, téléchargé par le wrapper, ont une version fixe mais aucune empreinte contrôlée. |
| T08 | Docker / image | **E**levation, **I**nformation disclosure : build mono-étape/root et `COPY . .` laissent des fichiers et des secrets dans l'image ; des bases anciennes augmentent l'exposition. | P1 | Construction en plusieurs étapes, utilisateur non privilégié, `.dockerignore` ; un Dockerfile `HIGH/CRITICAL` bloque la fusion. | **Intégré** : VULN-DOCKER-01 à 03 corrigés. Les CVE des images restent informatives. |
| T09 | Artefact JAR / image / livraison | **T**ampering, **S**poofing : remplacement d'un artefact ou d'un tag après tests, sans preuve vérifiable de provenance, fait consommer un binaire différent. | P1 | SBOM et attestation SLSA liés au commit ; la vérification contrôle dépôt, workflow, branche, commit et digest (`docs/provenance.md`). | **Intégré** pour le JAR : une copie modifiée est refusée. Les images ne sont pas attestées. |
| T10 | Journaux, résultats et responsabilités | **R**epudiation : changements de rôles, build, publication ou remplacement non attribuables ; journaux incomplets ou manipulables empêchent l'enquête. | P2 | Historique Git et des PR, journaux des runs, journal public Rekor pour les signatures. | **Partiel** : aucun journal d'audit dans l'application, artefacts conservés sept jours. |
| T11 | Build et dépendances externes | **D**enial of service : indisponibilité/abus d'un registre, épuisement du runner ou paquet trop coûteux bloque tests et livraison. | P2 | Délais maximaux par job, cache Maven, relance. | **Partiel** : Maven Central a déjà fait échouer deux runs. |

**STRIDE** : S = usurpation, T = altération, R = répudiation,
I = divulgation, D = déni de service, E = élévation de privilèges.
Cette matrice décrit des scénarios de risque, pas des incidents observés.

## 6. Contrôles par priorité

1. **CI sans privilège (P0), en place** : droits `contents: read`, PR sans
   secrets ni upload de JAR, actions épinglées par SHA complet, `main`
   protégée. Reste à exiger une approbation dès qu'un second compte
   contribue, avec un `CODEOWNERS` sur le workflow et les scripts.
2. **Analyses de sécurité (P1), en place** : Semgrep, Gitleaks, Trivy
   (dépendances, images, Dockerfiles) et Syft. Seuls un nouveau secret et un
   Dockerfile `HIGH/CRITICAL` bloquent ; la politique est dans
   `docs/security-gates.md`. Toujours distinguer détection, chemin exposé et
   exploitation démontrée.
3. **Livraison (P1), en place pour le JAR** : SBOM, attestation signée,
   vérification du producteur et du digest, test négatif sur une copie
   modifiée. Avant un vrai déploiement : attester aussi les images et
   vérifier leur origine au moment de les lancer.
4. **Application réelle, hors baseline du labo (P0/P1), non appliqué** :
   retirer les secrets du code et de l'historique avec rotation, fusionner le
   correctif des injections, du contrôle d'accès et de la XSS, valider les
   entrées, activer TLS et limiter la surface Actuator/CORS.

**Risque résiduel : élevé pour l'application**, malgré le binding local, car ses
vulnérabilités sont intentionnelles. Il est **réduit pour la chaîne de
livraison** : un nouveau secret détecté, un Dockerfile `HIGH/CRITICAL` ou un JAR
modifié sont refusés. La principale limite restante est qu'une PR peut modifier
les contrôles qui la jugent.

Références internes : `README.md`, `VULNERABILITIES.md`,
`backend/pom.xml`, `frontend/package-lock.json`, `backend/Dockerfile`,
`frontend/Dockerfile`, `docker-compose.yml`.
