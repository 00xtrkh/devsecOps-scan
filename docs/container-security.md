# Partie 8 — Sécurité des images et des Dockerfiles

L'application est volontairement vulnérable et n'est exécutée que dans le
laboratoire local. Cette étape réduit la surface du **runtime conteneurisé** ;
elle ne corrige pas les dépendances applicatives intentionnellement vulnérables,
les identifiants fictifs dans le code ou l'exposition de l'Actuator.

## Méthode reproductible

Les images avant correction proviennent de `main` à `26f3b7d` ; les images
après correction sont construites depuis la branche de la partie 8. Les
rapports locaux sont dans `end_result/08-docker/`, ignoré par Git.

```sh
docker build -t tasks-lab-backend:part8-before backend
docker build -t tasks-lab-frontend:part8-before frontend
# postgres:13.0 : image de départ du compose

docker build -t tasks-lab-backend:part8-after backend
docker build -t tasks-lab-frontend:part8-after frontend
docker compose pull db

trivy image --image-src docker --skip-db-update --skip-java-db-update \
  --offline-scan --scanners vuln --pkg-types os,library --format json \
  --output rapport.json NOM_IMAGE
trivy config --skip-check-update --format json \
  --output rapport-config.json backend/Dockerfile
```

Pour la première analyse locale du backend, la base Java de Trivy a été
téléchargée avant l'utilisation de `--skip-java-db-update`. Trivy 0.77.0,
DB vulnérabilités v2 du 29 décembre 2026 à 19:07 UTC et Java DB v1 du
30 décembre 2026 à 01:03 UTC. Les captures/rapports correspondent à cet état
daté ; une DB ultérieure, un autre digest ou une architecture différente
donnera des nombres différents. Les vérifications de Dockerfile ont utilisé
les règles embarquées de Trivy (cache de règles téléchargées absent).

Les scans ne sont pas des tests d'exploitation. Une ligne correspond à un
**avis Trivy** dans un résultat d'image, non à un CVE unique ni à une
vulnérabilité confirmée dans l'application. Il faut comparer séparément OS,
Java et binaire Go.

## Constats avant/après

- **Backend OS :** base Maven/Ubuntu 22.04, 156 paquets, **1 512 avis**
  (23 élevés, 1 162 moyens, 327 faibles) → runtime distroless
  Debian 12.13, 25 paquets, **223 avis** (6 critiques, 37 élevés,
  131 moyens, 46 faibles, 3 inconnus). Les avis ne sont pas directement
  appariables entre distributions : ce n'est pas « 1 289 CVE corrigées ».
- **Backend Java :** 389 composants / **127 avis** dans l'ancienne image
  Maven construite en une seule étape → 90 composants / **53 avis** dans
  le JAR seul du runtime. La disparition des bibliothèques de Maven est
  une **réduction de périmètre**, pas une mise à jour du JAR.
  `log4j-core:2.14.1` reste présent avec CVE-2021-44228 critique ;
  `tomcat-embed-core:11.0.22` porte aussi des avis. Les corrections
  applicatives et leur compatibilité sont hors de ce durcissement.
- **Frontend OS :** nginx/Debian 10.9 en fin de support, 135 paquets,
  **423 avis** (42 critiques, 147 élevés, 180 moyens, 45 faibles,
  9 inconnus) → nginx non privilégié/Alpine 3.24.2, 70 paquets,
  **16 avis** après `apk upgrade --no-cache`
  (4 critiques, 2 élevés, 10 moyens). Les 16 avis restants concernent
  `nginx:1.30.6-r1`, avec versions corrigées indiquées par Trivy
  `1.30.7-r0` ou ultérieures mais non disponibles dans les dépôts
  effectivement utilisés lors du build. Suivre la publication d'une
  image/d'un paquet corrigé et reconstruire plutôt que masquer ces avis.
  **Aucun module npm n'est embarqué dans l'image de service statique** ;
  les 143 composants npm du SBOM de la partie 7 couvrent le build et
  restent à surveiller séparément.
- **Base de données :** PostgreSQL 13.0/Debian 10.6 en fin de support,
  **400 avis OS + 154 avis du binaire Go `gosu`** → PostgreSQL
  17.12/Alpine 3.25.1, **13 avis OS + 66 avis Go**. L'avis critique
  restant sur `gosu` concerne la bibliothèque standard Go (CVE-2025-68121).
  Il ne prouve pas que l'entrée concernée soit atteignable.

Trivy config signalait initialement `DS-0002` (root) et `DS-0026`
(absence de `HEALTHCHECK`) sur les deux Dockerfiles ; le backend avait
aussi `DS-0031` (secret fictif dans `ENV`). Après correction, il ne
reste que **`DS-0026`** sur chacun. Le nouveau backend lance Java sous
UID/GID `65532`, le frontend nginx sous `101`. Le backend est construit
en deux étapes et son image finale ne copie que le JAR et le fichier
de labo ; le frontend ne copie que les actifs statiques. Les contextes
Docker excluent `target`, `node_modules`, `dist` et les `.env`.
La valeur `LAB_IMAGE_SECRET` a disparu de la configuration et de
l'historique de **la nouvelle image**. L'image initiale, ses couches
et l'historique Git restent vulnérables : ne pas les publier.
Les paramètres fictifs intégrés à `application.properties` dans le JAR
restent présents ; ils nécessitent une correction distincte.

La directive `HEALTHCHECK` n'a pas été ajoutée artificiellement au
runtime Java distroless (pas de shell ou `curl`) ; le service DB possède
son propre contrôle Compose, et `/actuator/health` du backend a été
vérifié séparément. Un contrôle adapté peut être ajouté au niveau de
l'orchestrateur avant un déploiement réel.

## Périmètre et exploitation

- Les trois bases sont **épinglées par digest d'index OCI** dans les
  Dockerfiles/Compose. L'épinglage rend le build traçable, mais impose
  des mises à jour régulières : un digest figé accumule des avis.
- Le port externe du frontend `127.0.0.1:5173` pointe maintenant
  sur `8080` dans le conteneur ; backend et PostgreSQL restent également
  liés à `127.0.0.1`. L'accès interne du backend à la DB utilise `db:5432`.
- La mise à niveau **PostgreSQL 13 → 17 n'est pas une migration des
  données**. Testée avec un projet Compose isolé et une nouvelle base.
  Sauvegarder et migrer explicitement un volume de données 13 existant
  avant de remplacer un conteneur réel ; `docker compose up` sur
  un ancien volume ne fait pas cette migration.
- `docker compose -p part8-smoke up --build -d` sur une pile isolée :
  frontend `200`, `/actuator/health` `UP` (`200` après démarrage),
  `/api/tasks` sans JWT `401`, trois services actifs. La pile de test
  a été arrêtée et ses **seuls** volumes temporaires supprimés ; les
  conteneurs arrêtés de la pile d'origine n'ont pas été touchés.
- Le job CI `Trivy / container images and Dockerfiles` refait les builds
  et scans sur les images finales, puis archive seulement une **synthèse
  de métadonnées** (pas les rapports complets susceptibles de contenir
  des valeurs embarquées). Les CVE connues du labo restent informatives ;
  les configurations Dockerfile **HIGH/CRITICAL** bloquent désormais
  le job (partie 10), tout comme un échec d'outil ou un inventaire invalide.

Voir `end_result/08-docker/EVIDENCE.md` pour les empreintes locales, rapports
JSON **expurgés des valeurs fictives**, captures et liens de CI. Un
SBOM, un rapport de CVE et une attestation de provenance sont trois objets
différents ; la provenance sera traitée en partie 9.
