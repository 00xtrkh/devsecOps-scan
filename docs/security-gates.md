# Partie 10 — Politique de Security Gates et expériences

L'application reste **volontairement vulnérable** et limitée au laboratoire
local (`127.0.0.1`). Une CI verte ne signifie ni absence de CVE ni
autorisation de déployer. Les contrôles bloquants portent sur **les
nouveaux risques définis par la politique** et les erreurs de scan ;
les vulnérabilités pédagogiques connues sont analysées sans être
présentées comme corrigées.

## Politique explicite

1. **Secrets dans les nouveaux commits — bloquant sur PR et push.**
   `Gitleaks / new commits` utilise Gitleaks 8.30.1 et `.gitleaks.toml`.
   En PR, il analyse tous les commits depuis la base commune ; sur
   `main`, le dernier HEAD. Une nouvelle détection fait échouer le job
   (code 1). Son contexte est l'un des checks requis du ruleset
   `Protect main - lab CI`. Une valeur historique fictive déjà présente
   ne crée pas une exception générale. Le rapport brut n'est pas
   archivé ; seul un résumé expurgé est conservé sept jours.
2. **Dockerfiles HIGH/CRITICAL — bloquant sur PR et push.**
   `Trivy / container images and Dockerfiles` construit et scanne les
   images finales. `scripts/container_summary.py` vérifie les
   inventaires puis rejette toute mauvaise configuration Dockerfile
   de gravité **HIGH** ou **CRITICAL**, quelle que soit la règle ou
   le service. `DS-0002` (utilisateur root, HIGH) et `DS-0031`
   (secret dans une couche, CRITICAL) en sont des exemples.
   Le rapport de métadonnées conserve uniquement les IDs/gravités
   bloquants ; même en cas d'échec, aucun extrait de source ni valeur
   de secret n'est téléversé. Les Dockerfiles actuels n'ont que
   `DS-0026` (absence de HEALTHCHECK, LOW), donc passent ce seuil.
   Le job sera ajouté aux checks requis du ruleset après sa
   première validation distante ; l'état du ruleset est une
   configuration GitHub **distincte du fichier YAML**.
3. **Autres échecs de sécurité et de qualité :** les tests Java et le
   build frontend requis échouent si le logiciel ne se construit pas.
   Semgrep échoue sur erreur d'outil/règle mais ses cinq défauts
   de baseline ne bloquent pas. Syft et les scanners Trivy échouent
   sur erreur d'outil ou inventaire invalide. Le job provenance
   (sur `main` seulement) échoue si le JAR original ne se vérifie
   pas, ou si sa copie modifiée se vérifie ; il n'est pas
   une condition PR, puisqu'il n'a jamais accès à OIDC en PR.
4. **Avis CVE : informatifs.** SCA, SBOM et image rapportent les
   vulnérabilités connues (par exemple Log4j et nginx) sans seuil
   bloquant artificiel. Un paquet présent ou un score CVSS ne
   prouve pas l'exploitation ; pour un vrai déploiement, définir
   une politique contextualisée (exposition, version corrigée,
   exploitabilité et durée d'exception) avant toute promotion.

La sévérité évaluée est celle du **rapport de configuration Trivy**,
pas celle des CVE image. `--skip-check-update` utilise ici les règles
embarquées de Trivy 0.77.0 faute de cache distant. Les deux premiers
gates ont des seuils mesurables ; ils ne sont pas une assertion que
toute l'application est saine.

## Gestion des faux positifs et des exceptions

- Examiner le chemin, la règle et le contexte du code/image avant
  de qualifier un signal. Les cinq résultats Semgrep de la baseline
  n'ont pas donné de faux positif confirmé ; MD5 est dans une route
  de démonstration et **pas** dans le hashage des comptes. Le PURL
  erroné de `spring-boot-security` dans le SBOM Java peut masquer
  un avis : une absence de détection n'est pas une correction.
- `DS-0026` reste **visible** et sous le seuil : le runtime Java
  distroless n'a ni shell ni `curl` ; la DB possède un healthcheck
  Compose et `/actuator/health` a été testé. Ce n'est pas une
  exclusion globale de règle ou une preuve de disponibilité.
- Aucune allowlist globale ni exception `HIGH/CRITICAL` n'est
  active. Si une règle Docker est un faux positif confirmé :
  documenter l'ID, le fichier/ligne, la preuve du runtime final,
  le responsable, la date d'expiration et la revue ; demander
  une dérogation **ciblée et temporaire** dans une PR distincte.
  Ne jamais réduire silencieusement le seuil pour faire passer CI.
  Un secret réel doit d'abord être révoqué/roté, même si son
  historique est ensuite corrigé.

## Cinq scénarios documentés

### 1 — SAST : nouveau rendu HTML brut (détection informative)

- **Risque :** injection de HTML/XSS stockée si la description
  provient d'un utilisateur.
- **Outil/config :** Semgrep 1.182.1,
  `lab-react-raw-html` dans `.semgrep/rules.yml` ; job
  `Semgrep / lab baseline` informatif sur les résultats connus.
- **Procédure :** branche locale `lab/semgrep-detection-demo`,
  ajout d'un composant de démonstration non monté, puis remplacement
  par un rendu texte React.
- **Observation :** **5 → 6 → 5 résultats** ; l'alerte
  `SastProbe.jsx:5` apparaît puis disparaît.
- **Impact :** le nouveau motif serait dangereux s'il était rendu
  avec une entrée non fiable ; la règle ne prouve pas un exploit.
- **Correction/prévention :** rendre du texte React ou assainir
  explicitement le HTML, revoir la provenance du contenu.
- **Nouveau test :** scan à cinq résultats et build frontend réussi.
  Voir [`sast-semgrep.md`](sast-semgrep.md) et les trois rapports
  locaux `end_result/04-sast-semgrep/`. **Pas de run GitHub de ce
  défaut temporaire revendiqué.**

### 2 — Secret fictif : gate Gitleaks requis

- **Risque :** nouveau secret commité, récupérable dans l'historique.
- **Outil/config :** Gitleaks 8.30.1, règle
  `lab-fictitious-secret`, check requis `Gitleaks / new commits`.
- **Procédure :** [PR de test #2](https://github.com/00xtrkh/devsecOps-scan/pull/2)
  avec un marqueur exclusivement fictif ; essai de suppression
  simple puis remplacement propre de l'historique de **cette
  branche de test seulement**.
- **Observation :** [run en échec `52423060743`](https://github.com/00xtrkh/devsecOps-scan/actions/runs/52423060743),
  puis [encore en échec `52423351737`](https://github.com/00xtrkh/devsecOps-scan/actions/runs/52423351737)
  après suppression du fichier : l'ancien commit restait scanné.
- **Impact :** la PR ne pouvait pas être fusionnée avec ce check
  requis ; un vrai secret devrait être révoqué même après retrait.
- **Correction/prévention :** valeur fictive retirée par
  remplacement de l'historique de test, sans exception de règle.
- **Nouveau test :** [run `52423576462`](https://github.com/00xtrkh/devsecOps-scan/actions/runs/52423576462)
  vert ; PR fermée **sans fusion**. Voir
  [`secrets-gitleaks.md`](secrets-gitleaks.md) et
  `end_result/05-secrets-gitleaks/EVIDENCE.md`. Ne pas publier
  la valeur du marqueur.

### 3 — Dépendance Maven : CVE analysée, correctif ciblé

- **Risque :** `commons-text:1.9` présent avec
  CVE-2022-42889 ; une présence ne démontre pas l'exploitabilité
  du chemin applicatif.
- **Outil/config :** Trivy 0.77.0 sur le POM résolu,
  SCA **informatif** ; tests JUnit obligatoires.
- **Procédure :** correction isolée
  `commons-text` **1.9 → 1.10.0** sur la PR #5, même base Trivy.
- **Observation :** inventaire Maven **100 composants**,
  **54 → 53 avis** ; la paire paquet/CVE ciblée disparaît,
  npm reste à 51 avis.
- **Impact :** réduction d'un risque identifié sans masquer
  les autres CVE du labo.
- **Correction/prévention :** mise à jour ciblée et revue de
  l'usage de l'interpolation des entrées utilisateur.
- **Nouveau test :** 15 tests Java réussis et
  [run PR `52642428520`](https://github.com/00xtrkh/devsecOps-scan/actions/runs/52642428520)
  vert. Voir [`sca-trivy.md`](sca-trivy.md) et
  `end_result/06-dependencies-trivy/EVIDENCE.md`.

### 4 — Docker : régression d'utilisateur root (gate bloquant)

- **Risque :** le runtime Java disposerait des privilèges root
  dans le conteneur.
- **Outil/config :** Trivy config 0.77.0, `DS-0002` **HIGH** ;
  seuil HIGH/CRITICAL de `scripts/container_summary.py`.
- **Procédure :** dans un essai local hors dépôt, remplacer
  uniquement le `USER 65532:65532` final par `USER root`.
  Ensuite tester cette régression dans une PR de laboratoire,
  puis restaurer l'utilisateur non privilégié.
- **Observation locale :** **DS-0002 HIGH** et **DS-0026 LOW**,
  gate code **1**. La baseline n'a que DS-0026 LOW et passe.
- **Impact :** augmentation des privilèges, avec un risque
  d'extension d'impact si le service est compromis.
- **Correction/prévention :** `USER 65532:65532` dans l'étape
  finale, sans modification des avis CVE.
- **Nouveau test :** tests unitaires du gate et scan initial
  vert ; **résultats et liens de PR à compléter** après
  l'expérience distante. Voir
  `end_result/10-security-gates/EVIDENCE.md`.

### 5 — Provenance : copie du JAR modifiée

- **Risque :** substitution d'un JAR après son build.
- **Outil/config :** `actions/attest@v4` (SLSA provenance v1)
  et GitHub CLI `gh attestation verify`, politique dépôt,
  workflow, branche, commit, bundle et racines Sigstore.
- **Procédure :** télécharger le JAR et son bundle du
  [run `main` `52730338237`](https://github.com/00xtrkh/devsecOps-scan/actions/runs/52730338237),
  vérifier l'original, ajouter des octets à **une copie
  locale** puis relancer les mêmes critères.
- **Observation :** original **code 0**, copie modifiée
  **code 1** avec digest différent.
- **Impact :** la copie ne correspond plus au sujet signé ;
  la vérification empêche de la confondre avec le JAR attesté.
- **Correction/prévention :** distribuer l'artefact du run
  autorisé et vérifier son identité/signature côté consommateur,
  sans modifier ni réattester arbitrairement une copie.
- **Nouveau test :** la vérification de l'original réussit à
  nouveau ; le job `main` exige le même échec de la copie.
  Voir [`provenance.md`](provenance.md) et
  `end_result/09-provenance/EVIDENCE.md`.

Les scénarios 1 et 3 sont **informatifs**, 2 et 4 sont des
**Security Gates PR**, 5 est un **contrôle de provenance sur `main`**.
Les preuves complètes, captures Chrome et URLs sont indexées
localement dans `end_result/10-security-gates/EVIDENCE.md`.
