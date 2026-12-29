# Partie 5 — Détection des secrets avec Gitleaks

> Toutes les valeurs du laboratoire sont **fictives**. Ne jamais utiliser de
> véritables identifiants dans une expérience ou un commit. La suppression
> d'un fichier ne supprime pas sa valeur des anciens commits.

## Historique et portée du contrôle

Le scan local complet de `main` avec **Gitleaks 8.30.1** et la configuration
`.gitleaks.toml` a détecté **10 occurrences dans 6 commits** : sept
`generic-api-key`, un `github-pat`, un `private-key` et un `curl-auth-user`.
Les chemins incluent `backend/src/main/resources/lab-private.pem`,
`frontend/.env`, `backend/src/main/resources/application.properties` et
`backend/lab-token.txt` (ce dernier a été supprimé du travail courant,
mais reste dans l'historique). Le rapport original **expurgé** et sa
synthèse de métadonnées sont dans `end_result/05-secrets-gitleaks/`, dossier
local exclu de Git. Ne pas intégrer de ligne de code, de correspondance
brute ou de valeur de secret dans les captures et artefacts CI.

Reproduction locale :

```sh
gitleaks version # 8.30.1
gitleaks git --config .gitleaks.toml --redact=100 \
  --report-format json --report-path history-redacted.json .
python3 scripts/gitleaks_summary.py history-redacted.json history-summary.json
```

Un code de sortie `1` est **attendu** pour cet historique délibérément
vulnérable ; il ne prouve pas à lui seul que les valeurs sont encore
utilisées. Les détecteurs génériques nécessitent un triage : ce sont des
indices de risque, pas une vérification de validité d'un identifiant.
La configuration conserve les détecteurs par défaut et ajoute uniquement
`lab-fictitious-secret` pour le test reproductible.

## CI : nouvelles occurrences bloquantes

Le job `Gitleaks / new commits` de `.github/workflows/ci.yml` installe
Gitleaks **8.30.1** depuis l'archive officielle Linux x64 vérifiée par
SHA-256 épinglé. Il utilise un checkout complet et **sans persistance des
identifiants**. Pour une PR vers `main`, il analyse chaque commit de la
base commune au HEAD (y compris le commit de fusion GitHub) ; pour un push
sur `main`, uniquement le HEAD nouvellement reçu. Une valeur introduite
dans un commit de PR puis supprimée dans le commit suivant reste détectée.

Les anciens résultats du laboratoire **ne sont pas ajoutés à une allowlist
globale** : le contrôle compare les nouveaux commits à l'historique
préexistant. Il échoue sur une nouvelle occurrence ; une erreur d'exécution
échoue également. Seul un JSON de métadonnées (`règle`, `chemin`, `commit`,
`ligne`) est archivé pendant sept jours, même si le scan échoue.
Le rapport brut est laissé sur le runner éphémère et **n'est pas téléversé**.
La sortie standard du scanner est masquée ; le rapport local est généré
avec `--redact=100`.

Limite : le push sur `main` n'inspecte que son dernier commit ; la protection
de branche et les contrôles PR doivent empêcher les pushs directs. Le
contrôle n'est pas une analyse de tout l'historique à chaque run, ni un
substitut à la rotation des vraies clés. Une PR qui réécrit proprement son
historique peut passer, mais les anciens commits peuvent encore être
accessibles sur un hôte Git ; **pour une vraie clé, la révoquer/faire tourner
avant toute autre opération** et examiner la purge des copies.

## Expérience et gestion sûre des secrets

Le test de détection doit utiliser un marqueur **fictif** sur une branche
isolée, capturer le run PR en échec sans afficher sa valeur, puis remplacer
l'historique de cette branche par des commits propres (et non seulement
supprimer le fichier dans un nouveau commit). Relancer la PR et enregistrer
son succès. Les SHAs, URLs, captures et comptes exacts seront inscrits
dans le dossier local d'évidence **après observation du run distant**.

Pour une application non pédagogique : ne jamais intégrer un identifiant
dans le dépôt, les images Docker ou le bundle React. Fournir les valeurs au
runtime depuis un gestionnaire de secrets avec droits minimaux (p. ex.
coffre-fort du fournisseur cloud), identités de workload/OIDC pour la CI,
rotation et journalisation d'accès. Les secrets GitHub Actions ne sont
fournis qu'aux jobs de confiance, jamais à la CI d'une PR non fiable.
Conserver localement un modèle `.env.example` sans valeur sensible et
ignorer les `.env` réels. La clé statique, les mots de passe et la paire
privée du labo seront traités séparément lors de la phase de correction ;
ils restent ici pour préserver la baseline pédagogique.
