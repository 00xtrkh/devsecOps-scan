# Partie 3 — Pipeline GitHub Actions

Le workflow [`.github/workflows/ci.yml`](../.github/workflows/ci.yml)
construit l'application **vulnérable du laboratoire uniquement**.
Il n'y a ni déploiement, ni publication d'image Docker, ni accès à des
identifiants réels. **Ne pas exécuter le JAR sur un réseau public.**

## Déclencheurs et résultats

- `pull_request` vers `main` : checkout, Java 17, compilation, tests JUnit,
  packaging du JAR ; en parallèle, Node 22, `npm ci --ignore-scripts` et
  build React. Aucun **JAR** n'est téléversé depuis une PR ; seule une
  synthèse SAST sans extrait de code est archivée depuis la partie 4.
- `push` sur `main` : mêmes contrôles, puis dépôt du JAR et de `SHA256SUMS`
  dans l'artefact Actions `tasks-lab-jar-<SHA du commit>` (conservation :
  7 jours). Le digest accompagne l'artefact pour détecter une altération
  accidentelle ; **il n'atteste pas de la provenance** et ne remplace pas
  une signature vérifiée par un destinataire indépendant.
- La partie 4 ajoute un troisième job `Semgrep / lab baseline` sur PR et push :
  règles locales, rapport de vulnérabilités connues et artefact
  `semgrep-summary-<SHA>` sans extrait de source. Voir
  [`sast-semgrep.md`](sast-semgrep.md). Le JAR reste limité au push sur `main`.
- La base de tests est H2 (`backend/src/test/resources/application-test.properties`) :
  les tests JUnit ne dépendent pas du PostgreSQL local. Les fichiers
  compilés du front ne sont pas publiés ; ils sont seulement vérifiés.

## Mesures de durcissement déjà présentes

- `permissions: contents: read` : le `GITHUB_TOKEN` du workflow ne peut pas
  écrire dans le dépôt. Aucun secret du dépôt n'est référencé dans les jobs.
- Événement `pull_request` et **pas** `pull_request_target` : les PR de forks
  restent dans le contexte non privilégié. Aucun JAR ni image n'est publié
  depuis une PR (le résumé Semgrep peut être archivé). Ne pas ajouter de
  secrets ni d'écriture aux jobs de PR.
- `actions/checkout` utilise `persist-credentials: false`. L'environnement
  CI est éphémère, limité par `timeout-minutes` ; aucune restauration d'un
  cache partagé avec une PR n'est configurée.
- Les actions officielles `checkout`, `setup-java`, `setup-node`,
  `setup-python` et `upload-artifact` sont épinglées par SHA complet,
  vérifié depuis les tags respectifs des dépôts `github.com/actions/*`. Lors d'une mise à jour,
  revérifier le dépôt officiel, le tag et son commit avant de changer le SHA.
- Dépendances npm verrouillées par `frontend/package-lock.json` et
  installation avec `--ignore-scripts`. Cela ne neutralise **pas** le code
  exécuté par `npm run build`, les tests Maven ou les dépendances compromises.

## Mesures restantes / limites

- **Protection de branche côté GitHub, à configurer et vérifier** : dans
  *Settings → Rules → Rulesets* (ou *Branches* si disponible), protéger
  `main`, exiger une PR et au moins une revue, interdire les push directs et
  exiger les contrôles `Java 17 / JUnit / JAR` et
  `React / production build` et `Semgrep / lab baseline`. Vérifier les noms
  exacts des checks après une première exécution et que la règle s'applique
  aux administrateurs
  selon la politique du groupe. Ce réglage distant **n'est pas contenu**
  dans le commit et n'a pas été appliqué ici.
- La politique de permissions de l'organisation et du dépôt doit également
  être vérifiée dans les paramètres Actions ; les permissions explicites du
  workflow constituent seulement une restriction locale à ce fichier.
- Un SHA-256 local et un nom contenant le commit ne constituent pas une
  attestation de provenance. Les scans Gitleaks/SCA/Trivy, le SBOM, la signature
  des artefacts, vérification côté consommateur et décision de livraison
  seront traités dans les parties ultérieures. Les dépendances et failles
  **volontaires** restent inchangées (`VULNERABILITIES.md`).
- Une PR peut toujours exécuter du code arbitraire dans ses tests ou scripts
  de build sur un runner standard. Ne lui donner ni secrets, ni accès réseau
  interne privilégié, ni permissions d'écriture. Le JAR uploadé après push
  sur `main` reste un **artefact du labo**, non un paquet de production.

## Vérification sur GitHub après push (non effectuée localement)

1. Ouvrir *Actions → Build and test (local lab)* et choisir un run de PR :
   vérifier les étapes checkout, Java/Node/Python, les tests JUnit, les deux
   builds et le résumé SAST. Confirmer l'absence d'upload JAR sur la PR.
2. Ouvrir un run de push sur `main` : vérifier le succès des trois jobs, puis
   télécharger l'artefact `tasks-lab-jar-<SHA>` et contrôler la présence du
   JAR et du fichier `SHA256SUMS`.
3. Comparer le checksum après extraction avec `sha256sum -c SHA256SUMS`
   depuis le répertoire du JAR. Cette vérification est seulement une
   comparaison avec le checksum joint au même artefact.
4. Relever l'URL du run, le SHA du commit, la durée, les éventuelles erreurs
   et la capture des contrôles requis dans le compte rendu du groupe.
   **Aucun journal de run distant n'est revendiqué par ce document.**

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
