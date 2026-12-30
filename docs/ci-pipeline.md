# Partie 3 — Pipeline GitHub Actions

Le workflow [`.github/workflows/ci.yml`](../.github/workflows/ci.yml)
construit l'application **vulnérable du laboratoire uniquement**.
Il n'y a ni déploiement, ni publication d'image Docker, ni accès à des
identifiants réels. **Ne pas exécuter le JAR sur un réseau public.**

## Déclencheurs et résultats

- `pull_request` vers `main` : checkout, Java 17, compilation, tests JUnit,
  packaging du JAR ; en parallèle, Node 22, `npm ci --ignore-scripts` et
  build React. Aucun **JAR** n'est téléversé depuis une PR ; les
  résumés SAST, Gitleaks et SCA ainsi que les SBOM CycloneDX (inventaire
  de paquets, sans contenu de secret) peuvent être archivés.
- `push` sur `main` : mêmes contrôles, puis dépôt du JAR et de `SHA256SUMS`
  dans l'artefact Actions `tasks-lab-jar-<SHA du commit>` (conservation :
  7 jours). Le digest accompagne l'artefact pour détecter une altération
  accidentelle ; **il n'atteste pas de la provenance** et ne remplace pas
  une signature vérifiée par un destinataire indépendant.
- La partie 4 ajoute un troisième job `Semgrep / lab baseline` sur PR et push :
  règles locales, rapport de vulnérabilités connues et artefact
  `semgrep-summary-<SHA>` sans extrait de source. Voir
  [`sast-semgrep.md`](sast-semgrep.md). Le JAR reste limité au push sur `main`.
- La partie 5 ajoute `Gitleaks / new commits` : le job bloque une nouvelle
  occurrence de secret sur les commits d'une PR ou d'un push vers
  `main`, sans bloquer chaque run sur l'historique fictif déjà présent.
  Voir [`secrets-gitleaks.md`](secrets-gitleaks.md).
- La partie 6 ajoute `Trivy / Maven and npm SCA` : inventaire des
  bibliothèques et avis connus (y compris dépendances npm de build),
  résumé archivé et scan **informatif** sur les CVE de la baseline.
  Une erreur de scan échoue. Voir [`sca-trivy.md`](sca-trivy.md).
- La partie 7 ajoute `Syft / CycloneDX SBOM` après les deux builds :
  SBOM du JAR et du lockfile npm, analyse Trivy de ces SBOM, et artefacts
  `cyclonedx-sbom-<SHA>` et `sbom-analysis-<SHA>`. Les avis connus
  restent informatifs ; l'absence d'un inventaire valide échoue.
  Voir [`sbom.md`](sbom.md).
- La partie 8 ajoute `Trivy / container images and Dockerfiles` après les
  deux builds : images de runtime backend/frontend, image PostgreSQL épinglée,
  scans OS et applicatifs, vérification des Dockerfiles. Le job conserve
  uniquement `container-summary-<SHA>` (métadonnées agrégées), jamais les
  rapports complets pouvant reprendre des valeurs embarquées. Les avis
  de vulnérabilités connus restent informatifs ; un Dockerfile
  `HIGH/CRITICAL`, un build, scan ou inventaire invalide échoue.
  Voir [`container-security.md`](container-security.md).
- La partie 9 ajoute `Attest / verify JAR provenance` après le build Java,
  **uniquement lors d'un push sur `main`** : attestation Sigstore/SLSA
  du JAR téléchargé du même run, vérification avec `gh` et échec
  attendu pour une copie modifiée. Bundle archivé comme
  `jar-provenance-<SHA>`. Voir [`provenance.md`](provenance.md).
- La partie 10 formalise les *Security Gates* : le contrôle Gitleaks
  bloque les nouvelles occurrences de secrets ; le job conteneurs
  bloque les configurations Dockerfile `HIGH/CRITICAL`. Les CVE de
  la baseline restent informatives. Voir
  [`security-gates.md`](security-gates.md).
- La base de tests est H2 (`backend/src/test/resources/application-test.properties`) :
  les tests JUnit ne dépendent pas du PostgreSQL local. Les fichiers
  compilés du front ne sont pas publiés ; ils sont seulement vérifiés.

## Mesures de durcissement déjà présentes

- `permissions: contents: read` par défaut : les jobs de PR ne peuvent pas
  écrire dans le dépôt. Seul le job de provenance **main-only** reçoit
  `id-token: write`, `attestations: write` et
  `artifact-metadata: write` pour signer/enregistrer l'attestation ;
  il ne reçoit aucun secret du dépôt ni permission d'écriture du code.
- Événement `pull_request` et **pas** `pull_request_target` : les PR de forks
  restent dans le contexte non privilégié. Aucun JAR ni image n'est publié
  depuis une PR (les résumés Semgrep et Gitleaks peuvent être archivés).
  Ne pas ajouter de
  secrets ni d'écriture aux jobs de PR.
- `actions/checkout` utilise `persist-credentials: false`. L'environnement
  CI est éphémère, limité par `timeout-minutes`. Le job SCA réutilise
  un cache Maven pour éviter la limite HTTP 429 de Maven Central ;
  il ne reçoit ni secret ni permission d'écriture.
- Les actions officielles `checkout`, `setup-java`, `setup-node`,
  `setup-python` et `upload-artifact` sont épinglées par SHA complet,
  vérifié depuis les tags respectifs des dépôts `github.com/actions/*`. Lors d'une mise à jour,
  revérifier le dépôt officiel, le tag et son commit avant de changer le SHA.
- Dépendances npm verrouillées par `frontend/package-lock.json` et
  installation avec `--ignore-scripts`. Cela ne neutralise **pas** le code
  exécuté par `npm run build`, les tests Maven ou les dépendances compromises.

## Mesures restantes / limites

- **Protection de branche côté GitHub** : le ruleset distant actif
  `Protect main - lab CI` cible la branche par défaut (`main`), exige une
  PR et les contrôles `Java 17 / JUnit / JAR`,
  `React / production build`, `Semgrep / lab baseline`,
  `Gitleaks / new commits` et, depuis la partie 10,
  `Trivy / container images and Dockerfiles`. Il interdit
  suppressions et force-pushs, sans exception explicite. **Zéro approbation
  requise** pour l'instant : le seul auteur ne peut approuver sa propre PR.
  Le contrôle Gitleaks a été ajouté aux checks requis après son premier
  run. La PR de test #2 a échoué sur ce check, puis passé après
  remplacement de l'historique de test. La PR de test #11 a échoué de même
  sur le check Docker, puis passé après correction. Cette configuration distante
  n'est pas portée par ce commit Git.
- La politique de permissions de l'organisation et du dépôt doit également
  être vérifiée dans les paramètres Actions ; les permissions explicites du
  workflow constituent seulement une restriction locale à ce fichier.
- Un SHA-256 local, un SBOM et un nom contenant le commit ne constituent
  pas une attestation de provenance. Le JAR de `main` dispose désormais
  d'un bundle vérifiable. La politique de blocage est décrite dans
  [`security-gates.md`](security-gates.md) et les failles **volontaires**
  restantes dans `VULNERABILITIES.md`.
- Une PR peut toujours exécuter du code arbitraire dans ses tests ou scripts
  de build sur un runner standard. Ne lui donner ni secrets, ni accès réseau
  interne privilégié, ni permissions d'écriture. Le JAR uploadé après push
  sur `main` reste un **artefact du labo**, non un paquet de production.

## Vérification sur GitHub

1. Ouvrir *Actions → Build and test (local lab)* et choisir un run de PR :
   vérifier les étapes checkout, Java/Node/Python, les tests JUnit, les deux
   builds et les résumés SAST/Gitleaks. Confirmer l'absence d'upload JAR
   sur la PR. Le job conteneurs archive uniquement une synthèse, pas une
   image Docker ni un rapport brut.
2. Ouvrir un run de push sur `main` : vérifier le succès des huit jobs, puis
   télécharger l'artefact `tasks-lab-jar-<SHA>` et contrôler la présence du
   JAR et du fichier `SHA256SUMS`.
3. Comparer le checksum après extraction avec `sha256sum -c SHA256SUMS`
   depuis le répertoire du JAR. Cette vérification est seulement une
   comparaison avec le checksum joint au même artefact.
4. Relever l'URL du run, le SHA du commit, la durée, les éventuelles erreurs
   et la capture des contrôles requis dans le compte rendu du groupe.
   Le run `52416406661` sur `main` (commit `afba0e1`) a été observé
   réussi avec trois jobs, **15 tests JUnit** et les artefacts JAR et
   résumé Semgrep. Plus récemment, la
   [PR #1](https://github.com/00xtrkh/devsecOps-scan/pull/1) a passé les
   quatre jobs (dont Gitleaks) et sa fusion a déclenché le
   [run `52422943765`](https://github.com/00xtrkh/devsecOps-scan/actions/runs/52422943765)
   sur `main`, également réussi avec trois artefacts. La PR #2 a démontré
   un check Gitleaks requis en échec, puis un nouveau run réussi après
   remplacement d'un historique de test fictif. Voir
   [`secrets-gitleaks.md`](secrets-gitleaks.md).

Commandes de reproduction locale (sans déploiement) :

```sh
cd backend
./mvnw -B --no-transfer-progress clean verify
cd ../frontend
npm ci --ignore-scripts
npm run build
```

Validation locale avant commit de cette partie : `actionlint` v1.7.11 n'a
signalé aucune erreur sur le workflow ; sous Java 17, `./mvnw clean verify`
a réussi avec **15 tests JUnit** et a produit le JAR ; sous Node 22,
`npm ci --ignore-scripts` puis `npm run build` ont réussi. L'installation
npm a signalé **3 vulnérabilités connues du labo** (2 high, 1 critical) :
le pipeline initial ne les bloque pas encore. La vérification
`sha256sum -c` du JAR local a réussi. Cela ne remplace pas l'examen des
journaux d'une exécution GitHub après le push.
