# Partie 4 — Analyse statique avec Semgrep

> Application **volontairement vulnérable et locale**. Les règles sont
> pédagogiques : elles ne constituent ni un audit complet ni une preuve
> automatique d'exploitabilité. Aucun défaut du scénario de base n'a été
> supprimé pour faire passer la CI.

## Configuration et exécution

Les cinq règles locales dans [`.semgrep/rules.yml`](../.semgrep/rules.yml)
analysent uniquement `backend/src/main/java` et `frontend/src` :

- `lab-java-sql-string-concatenation` : SQL construit par concaténation
  (`VULN-01`, CWE-89).
- `lab-java-shell-command` : appel du shell (`VULN-02`, CWE-78).
- `lab-java-unbounded-file-read` : lecture d'un chemin résolu sans
  confinement explicite (`VULN-03`, CWE-22).
- `lab-java-md5` : MD5 dans une route de laboratoire (`VULN-07`, CWE-327).
- `lab-react-raw-html` : `dangerouslySetInnerHTML` (`VULN-13`, CWE-79).

Reproduire localement avec Semgrep **1.182.1** :

```sh
semgrep scan --validate --config .semgrep/rules.yml \
  --metrics off --disable-version-check
semgrep scan --strict --config .semgrep/rules.yml \
  --metrics off --disable-version-check --json \
  --output /tmp/semgrep-results.json backend/src/main/java frontend/src
python3 scripts/semgrep_summary.py /tmp/semgrep-results.json \
  /tmp/semgrep-summary.json
```

Ne partager que le résumé de métadonnées (`règle`, `fichier`, `ligne`,
`sévérité`) ; le rapport brut peut contenir des extraits de source.
Les copies locales brutes et les résumés de cette expérimentation se
trouvent dans `end_result/04-sast-semgrep/`, **ignoré par Git**.

Le job `Semgrep / lab baseline` dans [`.github/workflows/ci.yml`](../.github/workflows/ci.yml)
reprend les mêmes commandes pour chaque PR vers `main` et chaque push sur
`main`. Il publie uniquement `semgrep-summary-<SHA>` pendant sept jours.
Il ne charge aucun secret ni configuration distante. Le scan est
**report-only** : les vulnérabilités connues du labo ne font pas échouer
le job. Une configuration invalide, une erreur d'analyse ou une installation
échouée font néanmoins échouer le job. La partie 10 conserve ce choix : un
nouveau défaut apparaît dans la synthèse mais **ne bloque pas** la PR. Voir
[`security-gates.md`](security-gates.md).

## Première campagne et triage local

Avec Semgrep 1.182.1, la configuration est valide et le scan de `main`
a trouvé **5 résultats, 0 erreur**, tous attendus. La validation et le
même scan ont réussi dans un conteneur Python 3.11 avec installation de
`semgrep==1.182.1`, comme dans le job CI :

1. `LabController.java:38` — concaténation du paramètre `term` dans SQL :
   chemin d'entrée exposé, **vrai positif**. La recherche est aussi sans
   filtre de propriétaire (`VULN-17`), défaut distinct non prouvé par
   cette règle.
2. `LabController.java:55` — shell `sh -c` recevant `host` :
   **vrai positif** pour le chemin dangereux.
3. `LabController.java:63` — lecture depuis `lab-files` après
   `resolve(name)` sans contrôle de répertoire : **vrai positif**.
4. `LabController.java:76` — MD5 dans la route `/api/hash` :
   **vrai positif sur la route de démonstration**, mais **pas** sur
   l'authentification des comptes, qui utilise BCrypt.
5. `TaskList.jsx:42` — rendu HTML de la description sans filtrage :
   **vrai positif** pour la XSS stockée de laboratoire.

**Faux positifs confirmés parmi ces cinq : aucun.** Les règles sont
volontairement simples et peuvent produire des alertes à examiner :
un appel shell avec une commande constante, un chemin déjà validé ailleurs,
MD5 comme somme non sécuritaire, un SQL concaténé avec constantes contrôlées,
ou du HTML préalablement nettoyé peuvent nécessiter un autre verdict.
La règle SQL ne fait pas d'analyse de flux complète ; la règle JSX ne
prouve pas à elle seule que le contenu est non fiable. Documenter toute
exception future, sans ignorer globalement les règles.

## Démonstration « introduire → détecter → corriger »

Une branche **locale non poussée** `lab/semgrep-detection-demo` conserve
deux commits de démonstration. Le composant `SastProbe.jsx` n'est
**pas monté dans l'application** : son rôle est de vérifier le détecteur
sans ajouter une nouvelle surface exposée au labo sur `main`.

1. Base `2b0f3d5` : **5 résultats**.
2. Commit `b68cf61` : ajout d'un composant avec HTML brut. Le scan
   trouve **6 résultats**, dont un nouveau
   `lab-react-raw-html` dans `SastProbe.jsx:5`.
3. Commit `d005dd7` : remplacement par le rendu texte React. Le scan
   retrouve **5 résultats** et **aucune alerte sur `SastProbe.jsx`**.
   Le build React (`npm ci --ignore-scripts`, `npm run build`) a réussi
   sur cette branche corrigée.

Les rapports `01-baseline.json`, `02-defect.json`, `03-fixed.json` et leurs
résumés sont conservés uniquement dans `end_result/04-sast-semgrep/`.
Les cinq alertes déjà connues (dont la XSS existante de `TaskList.jsx`)
restent intentionnellement présentes : **5 après correction ne veut pas
dire que l'application est devenue sûre**.

À faire après push autorisé : vérifier un run GitHub réel et conserver URL,
SHA, journaux, résumé téléchargeable et captures dans
`end_result/04-sast-semgrep/`. Aucune exécution distante ni capture
GitHub n'est revendiquée ici. Une PR créée seulement depuis le dernier
commit corrigé ne montrera plus le défaut temporaire : pour montrer le
détecteur sur GitHub, faire le test sur une PR de laboratoire **avant**
d'ajouter le correctif, puis rejouer le workflow après correction.
