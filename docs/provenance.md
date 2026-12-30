# Partie 9 — Intégrité et provenance du JAR

**Laboratoire vulnérable uniquement.** Un artefact signé peut encore contenir
des CVE, du code malveillant ou une configuration dangereuse : l'attestation
porte sur **l'origine et le digest**, pas sur la sûreté du logiciel.

## Chaîne de confiance

Dans [`.github/workflows/ci.yml`](../.github/workflows/ci.yml), le job
`Java 17 / JUnit / JAR` exécute les tests et archive le JAR avec un
`SHA256SUMS` sur un `push` vers `main`. Le nouveau job
`Attest / verify JAR provenance` dépend de ce build et ne s'exécute
**que sur `push` vers `main`**. Il télécharge le JAR exact de l'artefact
de ce run, contrôle le checksum, puis appelle `actions/attest@v4`
(épinglé par SHA) avec le **JAR comme sujet**, et non le ZIP d'Actions
ni le fichier de checksums. L'action émet une attestation in-toto avec
prédicat `https://slsa.dev/provenance/v1`, signée au moyen d'un
certificat éphémère Sigstore associé à l'identité OIDC GitHub Actions.
Le dépôt étant public, l'instance publique de Sigstore est utilisée.
Le bundle signé est archivé séparément sous `jar-provenance-<SHA>`.
L'artefact JAR et le bundle sont conservés **sept jours** par le workflow ;
l'attestation est aussi enregistrée auprès de GitHub.

Le workflow garde `contents: read` par défaut. **Seul** le job de
provenance, non exécuté sur PR, reçoit `id-token: write`,
`attestations: write` et `artifact-metadata: write` (plus
`contents: read`). Cela évite de délivrer ces permissions à un build
de PR non fiable. Il n'y a ni déploiement ni publication de l'image
ou du JAR dans un registre public.

Le même job utilise `gh attestation verify` pour imposer le dépôt,
le chemin du workflow signataire, `refs/heads/main`, le SHA source et
le type de prédicat SLSA (défaut du CLI). Il copie ensuite le JAR,
ajoute quelques octets **seulement à la copie**, et confirme que
la vérification avec **le même bundle et la même politique** échoue.
Le job échoue si l'original ne vérifie pas ou si la copie modifiée
vérifie par erreur. Le JAR modifié n'est pas téléversé.

## Vérification par le consommateur

Télécharger le JAR du run `main` et le bundle correspondant (même
SHA de commit). Dans le dossier contenant le JAR et `SHA256SUMS` :

```sh
sha256sum -c SHA256SUMS
gh attestation verify tasks-lab-0.0.1-SNAPSHOT.jar \
  --repo 00xtrkh/devsecOps-scan \
  --signer-workflow 00xtrkh/devsecOps-scan/.github/workflows/ci.yml \
  --source-ref refs/heads/main \
  --source-digest <SHA_COMPLET_DU_RUN> \
  --bundle <FICHIER_BUNDLE_JSON>
```

`--bundle` permet de vérifier le bundle téléchargé sans devoir récupérer
l'attestation par l'API. Le CLI doit disposer des racines de confiance
Sigstore ; pour un environnement entièrement hors ligne, exporter aussi
`gh attestation trusted-root` et passer `--custom-trusted-root`.
**Sans `--bundle`**, le CLI récupère les attestations auprès de GitHub,
ce qui confirme en plus qu'elles sont actuellement associées au dépôt
nommé ; il peut alors demander une authentification API. Pour une
vérification indépendante, télécharger l'artefact depuis le run de `main`
et conserver ensemble le SHA du run, l'URL du workflow, le bundle et
le résultat CLI. Ne pas utiliser un JAR recompilé localement : son
digest peut différer même à sources identiques.

Une preuve positive doit contenir le digest du **fichier JAR** et
l'identité attestée du dépôt/workflow ; un simple `SHA256SUMS` fourni
dans le même ZIP n'établit aucune identité indépendante. La vérification
de la copie modifiée démontre le lien cryptographique au digest,
mais ne remplace ni une revue du workflow ni un contrôle des
dépendances.

## Sigstore, Cosign, SLSA : rôles distincts

- **Sigstore** fournit des certificats éphémères et des mécanismes
  permettant de vérifier qui a signé une assertion. L'identité du
  workflow est ancrée dans le certificat, pas seulement dans une
  chaîne de texte du fichier de provenance.
- **Cosign** est un outil pour signer/vérifier des images, binaires et
  attestations. Il n'est **pas utilisé** pour signer ce JAR : l'action
  GitHub et `gh` fournissent ici la démonstration demandée.
- **SLSA** définit notamment un format de provenance et un cadre de
  maturité pour les builds. Utiliser le prédicat SLSA v1 **ne prouve
  aucun niveau SLSA**. Cette attestation est créée dans un job séparé
  qui télécharge l'artefact du build ; elle atteste le sujet du même run,
  mais n'isole pas un builder de confiance des dépendances ou des
  scripts de build non fiables.

Voir `end_result/09-provenance/EVIDENCE.md` (dossier local ignoré par Git)
pour les commandes exécutées, les captures Chrome, les empreintes et
les résultats positifs/négatifs réellement observés.
