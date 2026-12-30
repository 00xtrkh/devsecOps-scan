# Partie 6 — Sécurité des dépendances avec Trivy

> **Laboratoire local volontairement vulnérable.** Une version affectée
> identifiée par SCA ne prouve ni un chemin d'exploitation ni une
> compromission. Le tag `v0-vulnerable` et `main` conservent la référence
> avant correction ; les correctifs sont comparés sur une branche dédiée.

## Inventaire et méthode

Trivy **0.77.0** (archive Linux x64 vérifiée par SHA-256) a été exécuté le
**29 décembre 2026** avec la base de vulnérabilités v2 mise à jour le
29 décembre à 19:07 UTC. Les rapports JSON complets et la synthèse sont
dans `end_result/06-dependencies-trivy/` (ignoré par Git) :

```sh
trivy fs --scanners vuln --pkg-types library --format json \
  --output backend.json backend/pom.xml
trivy fs --skip-db-update --include-dev-deps --scanners vuln \
  --pkg-types library --format json --output frontend.json \
  frontend/package-lock.json
python3 scripts/trivy_summary.py backend.json frontend.json summary.json
```

- Maven : **100 composants** (14 directs, 85 indirects, 1 racine),
  **54 alertes** (15 critiques, 17 élevées, 22 moyennes). Le fichier
  `01-maven-dependency-tree.txt`, obtenu avec `./mvnw dependency:tree`,
  confirme les dépendances déclarées et leurs transitives. Par exemple
  `commons-text:1.9` est directe ; `tomcat-embed-core:11.0.22` est indirecte
  via les dépendances Spring Boot.
- npm : **142 composants** (6 directs, 136 indirects), **51 alertes**
  (1 critique, 20 élevées, 28 moyennes, 2 faibles). `--include-dev-deps`
  est indispensable pour inclure Vite, utilisé pendant le build mais non
  installé dans l'image nginx de service. `axios:1.7.3` et
  `lodash:4.17.15` sont directs ; `follow-redirects` est transitive.

Ce sont des **occurrences d'avis par paquet**, pas 105 attaques
indépendantes. Les scores et les versions corrigées proviennent du rapport
Trivy à la date du scan ; vérifier de nouveau avant tout déploiement.
Le scan SCA n'inclut pas les CVE des images OS (partie 8).

## Priorisation contextualisée

Signaux externes consultés le 29 décembre 2026 : catalogue
[CISA KEV](https://www.cisa.gov/known-exploited-vulnerabilities-catalog)
`2026.12.29` et
[FIRST EPSS](https://www.first.org/epss/). Leur copie limitée aux CVE
examinées se trouve dans `end_result/06-dependencies-trivy/`.
Une entrée KEV documente une exploitation connue **dans le monde**,
jamais une exploitation de notre application. EPSS est une probabilité
statistique d'exploitation observée dans les 30 jours, **pas** une
probabilité propre au labo.

1. **Priorité élevée, correctif ciblé — `commons-text:1.9`**, directe :
   CVE-2022-42889, **critique, CVSS 9,8**, EPSS **0,99931**, absente de la
   liste KEV consultée, correction **1.10.0**. `/api/template` passe
   `value` fourni par un utilisateur authentifié à
   `StringSubstitutor.createInterpolator()`. Le labo est sur loopback,
   mais le chemin d'entrée correspond à la condition décrite par
   [Apache](https://commons.apache.org/proper/commons-text/security.html).
   Aucun code malveillant n'a été exécuté ; la mise à jour réduit les
   lookups dangereux par défaut. Il restera à valider les entrées et à
   retirer les lookups inutiles lors du durcissement applicatif.
2. **Priorité élevée, examen séparé — `log4j-core:2.14.1`**, directe :
   CVE-2021-44228, **critique, CVSS 10,0**, EPSS **0,99999**, **présente**
   dans KEV (ajoutée le 10 décembre 2021). Le core est présent, mais
   le code utilise SLF4J et aucune invocation du core n'a été
   démontrée. La présence n'établit pas Log4Shell dans ce service.
   Supprimer la dépendance si inutile ou passer à une version maintenue
   après vérification du graphe de logging : travail distinct.
3. **À traiter dans la gestion de la plateforme — `tomcat-embed-core:11.0.22`**,
   indirecte et active dans le serveur HTTP : Trivy recense notamment
   des avis critiques et des correctifs ultérieurs. Mettre à jour via
   la BOM Spring Boot compatible, avec tests complets, plutôt que forcer
   un JAR Tomcat isolé sans vérifier la cohérence du framework.
4. **À examiner selon l'usage — `postgresql:42.7.1`**, directe à
   l'exécution : CVE-2024-1597, **critique, CVSS 9,8**, EPSS **0,04810**,
   correction **42.7.2** pour cet avis. Selon l'avis, elle nécessite
   `PreferQueryMode=SIMPLE` et des placeholders particuliers ; ce mode
   n'est pas configuré dans le labo. La SQLi volontaire de `/tasks/search`
   est **un autre défaut**. Mettre à jour le pilote après vérification
   de compatibilité ; ne pas prétendre exploiter cette CVE ici.
5. **Priorité liée au contexte — `vite:6.4.1`**, dépendance directe
   de développement : CVE-2026-140097, critique, avec correctif signalé
   dans la branche 6.4.6. Le scénario décrit un serveur de développement
   exposé au réseau ; celui du labo écoute sur `127.0.0.1` et le serveur
   Vite n'est pas dans l'image nginx finale. Le build reste une surface
   distincte à tenir à jour.
6. **Priorité plus basse pour l'avis ciblé — `lodash:4.17.15`**, directe :
   CVE-2021-23337, élevée, CVSS 7,2, EPSS **0,20608**, correction
   **4.17.21**. L'avis concerne `template`, alors que l'application
   importe `orderBy`. Le paquet reste à mettre à jour pour d'autres avis,
   sans affirmer que cette injection de commande a été reproduite.

## CI et limites

Le job `Trivy / Maven and npm SCA` utilise la même version **0.77.0**,
vérifie l'archive par empreinte SHA-256 fixe, scanne les deux manifests et
publie uniquement une synthèse de métadonnées (paquet, version, CVE,
gravité, correction). Les rapports détaillés restent locaux. Le job est
**informatif** sur les CVE connues du labo : une erreur de téléchargement,
de scan, un inventaire vide ou une synthèse invalide fait échouer le job ;
les alertes existantes ne bloquent pas la baseline. La partie 10 conserve ce
choix : voir [`security-gates.md`](security-gates.md). Un premier run de la
[PR #4](https://github.com/00xtrkh/devsecOps-scan/pull/4) a échoué sur
un **HTTP 429 de Maven Central**, tandis que les quatre autres jobs
passaient. La correction prépare le cache avec `mvn dependency:resolve`,
puis force `--offline-scan` pour le POM ; le scan hors ligne local a
retrouvé les **100 composants et 54 avis** de la référence. Le
[second run de la PR #4](https://github.com/00xtrkh/devsecOps-scan/actions/runs/52641791391)
a passé **5/5 jobs** et confirmé 100 composants / 54 avis Maven et
142 / 51 npm. La PR a été fusionnée en `2481037`. Le premier
[run en échec](https://github.com/00xtrkh/devsecOps-scan/actions/runs/52641340231)
reste conservé pour expliquer la correction du workflow.

## Correctif ciblé et comparaison

Sur `fix/commons-text-cve-2022-42889` (commit de correction `93941cb`),
`commons-text` passe de **1.9 à 1.10.0** dans `backend/pom.xml`.
Les deux scans Trivy ont utilisé la **même base locale** du
29 décembre 2026 à 19:07 UTC, sans actualisation entre les mesures :

- **Avant** (`main` à `7514aae`) : 100 composants Maven, **54 alertes**
  dont 15 critiques, CVE-2022-42889 présente sur `commons-text:1.9`.
- **Après** (`93941cb`) : 100 composants Maven, **53 alertes**
  dont 14 critiques, CVE-2022-42889 **non détectée** sur
  `commons-text:1.10.0`. Aucun nouvel avis n'apparaît dans la
  comparaison des couples `(paquet, CVE)`.
- `./mvnw -B --no-transfer-progress clean verify` : **15 tests réussis,
  0 échec**, JAR produit. Le frontend et son lockfile n'ont pas changé
  dans cette correction ; le scan npm de référence reste **51 avis**.

Les rapports JSON détaillés, la comparaison limitée aux métadonnées et
les logs Maven sont conservés dans `end_result/06-dependencies-trivy/`.
Ce résultat démontre la disparition **de cet avis dans ce scan** et
l'absence de régression dans les tests existants ; il ne démontre pas
à lui seul que `/api/template` est entièrement sûr. Les autres avis
Maven/npm demeurent à traiter selon leur contexte. La
[PR de correction #5](https://github.com/00xtrkh/devsecOps-scan/pull/5) a passé
**5/5 jobs** dans le
[run `52642428520`](https://github.com/00xtrkh/devsecOps-scan/actions/runs/52642428520) :
100 composants / **53 avis** Maven, 142 / **51 avis** npm. Elle a
été fusionnée en `1855cc3`. Le
[run de `main` `52642750396`](https://github.com/00xtrkh/devsecOps-scan/actions/runs/52642750396)
a également passé les **cinq jobs** et produit quatre artefacts
(JAR et trois synthèses). Captures et rapports avant/après :
`end_result/06-dependencies-trivy/EVIDENCE.md` (local, non poussé).
