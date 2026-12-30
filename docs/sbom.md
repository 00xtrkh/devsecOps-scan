# Partie 7 — Inventaire CycloneDX avec Syft

> Application volontairement vulnérable, **laboratoire local uniquement**.
> Un composant présent dans un SBOM n'est pas une preuve d'exploitation.
> Les images Docker et leurs paquets système sont analysés en partie 8
> ([`container-security.md`](container-security.md)).

## Périmètre et reproduction

Le 30 décembre 2026, Syft **1.58.0** (archive officielle Linux amd64,
SHA-256 `8bf6b1b9f1cd0b9eaca595f8f4b45f5d2815850a5b0f78d31fac0023772d24e8`)
a généré deux SBOM **CycloneDX JSON 1.7** :

```sh
cd backend && ./mvnw -B --no-transfer-progress clean verify && cd ..
syft scan file:backend/target/tasks-lab-0.0.1-SNAPSHOT.jar \
  -o cyclonedx-json=backend-sbom.cdx.json
SYFT_JAVASCRIPT_INCLUDE_DEV_DEPENDENCIES=true \
  syft scan dir:frontend --exclude '**/node_modules/**' \
  --exclude '**/dist/**' --source-name tasks-lab-frontend \
  --source-version 0.0.1 -o cyclonedx-json=frontend-sbom.cdx.json
```

Le **JAR exécutable** est examiné pour les bibliothèques Java embarquées
à l'exécution. Le **lockfile npm** est examiné avec les dépendances de
développement, car Vite est utilisé pendant le build ; les arbres
`node_modules` et `dist` sont exclus pour éviter de confondre un binaire
installé ou une sortie de build avec l'inventaire verrouillé. Cette
méthode ne constitue **pas** un SBOM des images de conteneurs.
Le projet npm lui-même est compté parmi les composants.

### Composants et relations observés

- Java : **91 composants** dans le SBOM, dont **90 bibliothèques** et
  une entrée de fichier JAR. Exemples de PURL :
  `pkg:maven/org.apache.commons/commons-text@1.10.0` (dépendance
  directe déclarée dans `backend/pom.xml`) et
  `pkg:maven/org.apache.tomcat.embed/tomcat-embed-core@11.0.22`
  (transitive de Spring Boot). `log4j-core:2.14.1` reste présent.
  Le graphe du JAR donne principalement les bibliothèques rattachées
  à l'application, **sans distinguer fiablement** directes et
  transitives : consulter le POM et
  `end_result/06-dependencies-trivy/01-maven-dependency-tree.txt`
  pour cette distinction. Un SBOM local supplémentaire du POM montre
  les déclarations directes mais certaines versions gérées par la
  BOM Spring Boot y sont `UNKNOWN` ; il ne remplace pas le JAR.
- npm : **144 composants**, dont **143 bibliothèques** (142
  dépendances plus `tasks-lab-frontend`) et une entrée de lockfile.
  Le graphe CycloneDX montre que le projet dépend directement
  d'`axios:1.7.3` et que cet `axios` dépend de
  `follow-redirects:1.16.3` (transitive). `vite:6.4.1` est une
  dépendance **directe de développement** selon `package.json` ;
  il figure dans le SBOM grâce à
  `SYFT_JAVASCRIPT_INCLUDE_DEV_DEPENDENCIES=true`, même si le graphe
  racine de Syft n'y ajoute pas l'arête `devDependency`.

Ces totaux décrivent **deux périmètres distincts**. Le scan du POM
résolu de la partie 6 comptait 100 paquets, dont des éléments qui ne
sont pas dans le JAR d'exécution ; il ne faut pas comparer directement
100 à 90 comme s'il s'agissait d'une correction.

## Vulnérabilités associées aux SBOM

Trivy **0.77.0**, base v2 mise à jour le 29 décembre 2026 à 19:07 UTC :

```sh
trivy sbom --skip-db-update --offline-scan --scanners vuln \
  --pkg-types library --format json --output backend-sbom-trivy.json \
  backend-sbom.cdx.json
trivy sbom --skip-db-update --offline-scan --scanners vuln \
  --pkg-types library --format json --output frontend-sbom-trivy.json \
  frontend-sbom.cdx.json
python3 scripts/sbom_summary.py backend-sbom.cdx.json \
  frontend-sbom.cdx.json backend-sbom-trivy.json \
  frontend-sbom-trivy.json sbom-analysis-summary.json
```

- JAR Java : **90 bibliothèques, 52 avis** (13 critiques, 17 élevés,
  22 moyens). Exemple :
  `log4j-core:2.14.1` et CVE-2021-44228, critique. Sa présence dans
  le JAR ne démontre pas que cette faille est exploitable dans le service.
- npm : **143 bibliothèques, 51 avis** (1 critique, 20 élevés,
  28 moyens, 2 faibles). Exemple : `vite:6.4.1` et
  CVE-2026-140097, critique. Le serveur de développement écoute
  normalement sur `127.0.0.1` et n'est pas servi par nginx en
  production ; ce contexte limite le scénario, sans rendre inutile
  une mise à jour.

**Limite constatée :** Trivy avertit qu'un SBOM tiers peut produire
des détections inexactes. Syft attribue à
`spring-boot-security:4.1.0` le PURL
`pkg:maven/spring-boot-security/spring-boot-security@4.1.0`,
alors que le groupe correct est `org.springframework.boot`.
Le JAR contient réellement `spring-boot-security-4.1.0.jar`, mais
le scan **du SBOM** ne lui attribue pas CVE-2026-59414.
Le scan **du POM** de la partie 6 la relève et compte **53 avis**
après le correctif Commons Text, contre 52 dans le SBOM du JAR.
Il faut donc garder le scan du manifeste en parallèle et ne jamais
interpréter cette différence comme une vulnérabilité corrigée.
Rapports JSON complets et comparaison dans `end_result/07-sbom/`
(ignoré par Git).

## CI et trois documents à ne pas confondre

Le job `Syft / CycloneDX SBOM` attend les builds Java et React réussis,
reconstruit le JAR sur son runner isolé, vérifie les archives Syft et
Trivy par SHA-256, génère les **deux SBOM** et les archive sous
`cyclonedx-sbom-<SHA>`. Il scanne ensuite ces SBOM avec Trivy et archive
une synthèse sans descriptions d'avis sous `sbom-analysis-<SHA>`.
La validation échoue si le format, l'inventaire ou le scan sont
incomplets ; les CVE **connues** de cette baseline sont informatives.
Les artefacts GitHub sont conservés **7 jours** et doivent être
sauvegardés localement pour le rapport. Aucun JAR n'est téléversé
depuis une PR ; la génération de son SBOM s'effectue dans le runner.

- **SBOM** : liste de composants, versions et relations documentées ;
  il ne dit pas à lui seul si un avis affecte le projet.
- **Rapport de vulnérabilités** : rapproche ces composants d'avis
  d'une base **à une date donnée**. Il dépend des identifiants de
  paquets et des conditions réelles d'exploitation.
- **Attestation de provenance** : déclaration vérifiable du producteur,
  de la source et des conditions de build (partie 9). Un SBOM,
  son SHA-256 ou un simple artefact Actions **n'est pas une
  attestation signée**. Aucune provenance n'est revendiquée ici.
