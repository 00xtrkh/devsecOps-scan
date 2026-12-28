# Inventaire de la version `v0-vulnerable`

**Application volontairement vulnérable ; laboratoire local uniquement.**
Les références CVE des bibliothèques sont des hypothèses à confirmer par un
scan et par l'analyse des conditions d'exploitation. Une version présente
n'implique pas nécessairement qu'un chemin de code exploitable existe.

Dans la section suivante, `LabController.java`, `TaskController.java` et
`LabErrorHandler.java` désignent les fichiers sous
`backend/src/main/java/ma/enset/taskslab/controller/` ;
`LabJwtSecret.java` se trouve sous
`backend/src/main/java/ma/enset/taskslab/config/`.

## Code et configuration

- **VULN-01** — `LabController.java`, recherche SQL :
  injection SQL, **CWE-89**. Semgrep ; **chemin exploitable** depuis l'entrée
  `term`. Prévu : paramétrer la requête.
- **VULN-02** — `LabController.java`, diagnostic : injection de commande,
  **CWE-78**. Semgrep ; **chemin exploitable** depuis `host`. Prévu : supprimer
  le shell et autoriser uniquement des diagnostics prédéfinis.
- **VULN-03** — `LabController.java`, téléchargement : traversée de répertoire,
  **CWE-22**. Semgrep ; **chemin exploitable** depuis `name`. Prévu : normaliser
  le chemin puis vérifier son appartenance au répertoire autorisé.
- **VULN-04** — `LabController.java`, interpolation : lookups non fiables,
  **CWE-917**, `commons-text` 1.9 / **CVE-2022-42889**. Semgrep et Trivy ;
  **chemin exposé** par `value`, impact réel à confirmer selon environnement.
  Prévu : mise à jour et suppression des lookups dangereux.
- **VULN-05** — `TaskController.java` et `AdminTaskController.java`,
  création/modification : absence de validation des champs de tâche,
  **CWE-20**. Semgrep/règle dédiée ; **chemin exposé**, le type et la taille
  des champs ne sont pas contrôlés. Prévu : DTO validés.
- **VULN-06** — `TaskController.java`, `@CrossOrigin("*")` : CORS permissif,
  **CWE-942**. Semgrep ; **configuration active**. Prévu : liste d'origines
  autorisées.
- **VULN-07** — `LabController.java`, hachage et journalisation : MD5
  (**CWE-327**) et mot de passe en logs (**CWE-532**). Semgrep ; **chemin
  exposé**. Prévu : supprimer la route, ne pas journaliser les secrets,
  utiliser un algorithme dédié aux mots de passe si nécessaire.
- **VULN-08** — `LabErrorHandler.java`, traces HTTP : divulgation
  d'informations, **CWE-209**. Semgrep ; **configuration active**. Prévu :
  erreur générique côté client, traces uniquement dans les journaux protégés.
- **VULN-09** — `LabJwtSecret.java` et `JwtService.java` : clé de signature
  JWT fictive codée en dur, **CWE-798 / CWE-321**. Gitleaks/Semgrep ;
  **utilisée réellement pour signer et vérifier les jetons HS256**. Prévu :
  retirer la constante et utiliser un gestionnaire de secrets avec rotation.
- **VULN-10** — `application.properties`, `docker-compose.yml` : secrets DB,
  API et admin fictifs en clair, **CWE-798**. Gitleaks ; **présents** dans les
  fichiers. Prévu : injection à l'exécution depuis un magasin de secrets.
- **VULN-11** — `application.properties` : Actuator exposé entièrement,
  **CWE-200**. Semgrep/règle de configuration ; **configuration active**.
  Prévu : limiter l'exposition aux endpoints strictement nécessaires.
- **VULN-12** — `frontend/.env`, `frontend/src/api/client.js` : clé fictive dans
  un bundle client, **CWE-200**. Gitleaks et inspection du bundle ;
  **présente côté navigateur**. Prévu : ne pas placer de secret dans `VITE_`.
- **VULN-13** — `frontend/src/components/TaskList.jsx` : `dangerouslySetInnerHTML`,
  XSS stockée, **CWE-79**. Semgrep ; **chemin exposé** depuis la description
  sauvegardée. Prévu : rendu texte React sans HTML non fiable.
- **VULN-14** — `backend/src/main/resources/lab-private.pem` : clé privée
  RSA fictive versionnée, **CWE-321**. Gitleaks ; **présente seulement**,
  sans usage applicatif. Prévu : retirer de l'historique d'une vraie application,
  révoquer les clés réelles et injecter les clés à l'exécution.
- **VULN-15** — commit temporaire d'un token fictif : historique Git,
  **CWE-798**. Gitleaks avec scan d'historique ; **présent dans un ancien
  commit**. Prévu : rotation/révocation pour un vrai token et prévention.
- **VULN-17** — `LabController.java`, recherche sans filtre de propriétaire :
  divulgation de tâches entre comptes, **CWE-639**. Test d'intégration et
  revue de code/Semgrep avec règle adaptée ; **exploitable par un utilisateur
  authentifié** sans rôle admin. Prévu : ajouter une condition de propriété
  dans une requête paramétrée et vérifier l'autorisation côté serveur.
- **VULN-18** — `backend/src/main/java/ma/enset/taskslab/config/SecurityConfig.java` :
  JWT transmis sans TLS, CSRF désactivé, **CWE-319** pour le transport non
  chiffré. Revue de configuration ; **actif sur loopback seulement**. Prévu :
  HTTPS, politique CORS stricte et gestion des jetons adaptée au déploiement.
- **VULN-19** — `frontend/src/App.jsx`, `JwtService.java` : la déconnexion
  supprime uniquement le JWT de la mémoire du navigateur ; un jeton déjà
  émis reste valide jusqu'à son expiration (une heure), **CWE-613**.
  Test d'intégration/revue ; **actif**. Prévu : mécanisme de révocation ou
  durée plus courte selon les besoins.

Le stockage BCrypt de `LabUser.passwordHash` concerne seulement les comptes
de l'application ; il ne corrige pas VULN-07 (`/api/hash`). La route
`/actuator/**` reste volontairement publique dans `SecurityConfig.java`.

## Dépendances (versions intentionnelles, non malveillantes)

- **VULN-DEP-01** — `backend/pom.xml`, `commons-text:1.9`,
  **CVE-2022-42889**. Trivy ; **utilisée** via l'interpolateur VULN-04.
  Prévu : version corrigée et suppression du lookup dangereux.
- **VULN-DEP-02** — `backend/pom.xml`, `log4j-core:2.14.1` et propriété
  `log4j2.version`, **CVE-2021-44228**. Trivy ; **dépendance présente mais
  aucune utilisation explicite du core par le code**. Le pont SLF4J et l'API
  Log4j 2.25.3 ont été ajoutés séparément pour permettre à Boot 4 de démarrer
  malgré l'ancien core présent. Ne pas affirmer que l'exploitation Log4Shell
  a été prouvée. Prévu : supprimer si inutile et mettre à jour la gestion
  de version.
- **VULN-DEP-03** — `backend/pom.xml`, `commons-collections:3.2.1`,
  sérialisation risquée, **CWE-502**. Trivy pour les avis disponibles ;
  **présente mais aucune désérialisation dans le code**. Prévu : supprimer.
- **VULN-DEP-04** — `backend/pom.xml`, `postgresql:42.7.1`,
  **CVE-2024-1597** à vérifier avec Trivy. **Pilote utilisé** mais conditions
  de la CVE non démontrées par le CRUD. Prévu : mettre à jour le pilote.
- **VULN-DEP-05** — `frontend/package.json`, `axios:1.7.3` : vulnérabilités
  à identifier par scan de la version installée. Trivy ; **bibliothèque
  importée et utilisée** pour l'API, exploitabilité à évaluer. Prévu :
  version maintenue.
- **VULN-DEP-06** — `frontend/package.json`, `lodash:4.17.15`,
  **CVE-2021-23337** à confirmer par scan. Trivy ; **bibliothèque utilisée
  pour `orderBy`**, pas pour `template`. Prévu : version corrigée.
- **VULN-DEP-07** — `frontend/package.json`, `vite:6.4.1` : `npm audit`
  remonte une sévérité **critical** au moment de la création. Trivy/npm audit ;
  **dépendance de build/dev**, absente du conteneur nginx de service.
  Prévu : mettre à jour l'outil de build compatible avec l'environnement.

Pour l'analyse SCA du front, scanner `frontend/package-lock.json` ou le
répertoire source : les paquets npm du build ne sont pas tous présents
individuellement dans l'image nginx finale.

## Conteneurs

- **VULN-DOCKER-01** — `backend/Dockerfile` : build mono-étape, root,
  `COPY . .` et absence de `.dockerignore`, **CWE-250** pour root.
  Trivy/configuration et inspection ; **actif**. Prévu : étapes séparées,
  utilisateur non privilégié, contexte réduit.
- **VULN-DOCKER-02** — `backend/Dockerfile` : secret fictif `ENV` dans une
  couche, **CWE-312**. Trivy/configuration et inspection ; **présent**.
  Prévu : injection à l'exécution sans persistance dans l'image.
- **VULN-DOCKER-03** — `frontend/Dockerfile` : vieilles images `node:18`
  et `nginx:1.18.0`, service root, pas de `HEALTHCHECK`, **CWE-250** pour
  root. Trivy image/configuration ; **actif**. Prévu : images maintenues,
  utilisateur non privilégié, HEALTHCHECK.
- **VULN-DOCKER-04** — `docker-compose.yml` : `postgres:13.0` et mot de
  passe fictif en clair. Trivy image/configuration ; **actif localement**.
  Prévu : base maintenue et gestion de secrets.

Les corrections ci-dessus sont **prévues, non appliquées** à cette version.
Les futures comparaisons doivent conserver le résultat brut du scan et les
conditions d'exploitation, sans inventer de preuve.
