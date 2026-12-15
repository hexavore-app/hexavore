# Hexavore : consignes pour Claude

Application Android de suivi alimentaire : libre (GPL-3.0), gratuite, sans compte, sans serveur, sans télémétrie. Kotlin, Jetpack Compose, Room, Hilt, minSdk 26, targetSdk 36. `applicationId = app.hexavore`, paquets `app.hexavore.*`. Le site `hexavore.app` est un autre dépôt (`hexavore-app/hexavore-site`), qui publie la politique de `confidentialite/`.

## Lire seulement ce qui sert

`docs/` décrit ce qui **est** (~830 lignes en tout). Ouvrir la page utile à la tâche, pas tout le dossier.

| Tâche | Lire |
|---|---|
| Fonction, périmètre, contraintes fermes | `docs/produit.md` |
| Formules, objectifs, garde-fous | `docs/nutrition.md` |
| CIQUAL, Open Food Facts, recherche, portions | `docs/aliments.md` |
| Fournisseurs d'IA, prompts, clés, erreurs | `docs/ia.md` |
| Base, invariants, migrations, export, ce qui sort | `docs/donnees.md` |
| Couleurs, mouvement, accessibilité | `docs/interface.md` |
| Modules, ports, langue, ViewModels | `docs/architecture.md` |
| Tests, analyse statique, pièges, CI, livraison | `docs/developpement.md` |
| Fiche Play Store, captures, notes de version | `tooling/fiche/README.md`, `tooling/fiche/fiche-play-store.md` |

Le reste du pourquoi vit dans le KDoc à côté du code. Chercher par symbole (`grep -rn`) plutôt que de parcourir les modules.

## Carte

- `:domain` : Kotlin pur. Modèles, règles, cas d'usage (`usecase/`) et **ports**. Sous-paquets par sujet : `diary`, `food`, `goal`, `nutrition`, `progress`, `opening` (messages d'ouverture, girouette `Novelty`), `ai`, `backup`…
- `:data:*` (stockage à nous) et `:integration:*` (services tiers) : les adaptateurs des ports.
- `:feature:*` : un écran ou un groupe d'écrans, un `ViewModel` par écran.
- `:core:designsystem` (thème, couleurs, composants), `:core:database` (Room, `ciqual.db`), `:core:testing` (faux des ports), `:core:ui-testing` (montage d'écran, `assertAccessible`).
- `:app` : graphe Hilt, navigation, tests instrumentés. `build-logic/` : plugins `hexavore.*` et règles detekt maison.
- `tooling/` : tout ce qui n'entre pas dans l'APK (import CIQUAL, fiche, dessins, icône, revue des versions).

## Commandes

```
./gradlew :domain:test                      # le plus rapide : la logique métier
./gradlew :feature:home:testDebugUnitTest   # un module Android (Robolectric)
./gradlew check                             # tout ce que la CI juge, avant de pousser
./gradlew assembleDebug installDebug        # installe par-dessus l'existant
./gradlew ktlintFormat                      # sûr, mais relire le diff
python -m unittest discover -s tooling/fiche/tests
```

Lancer la plus petite preuve qui suffit pendant le travail, puis `check` complet avant de pousser.

## Règles fermes

**Produit**
- Les cinq contraintes de `docs/produit.md` ne se négocient pas : aucun serveur, hors-ligne d'abord, la clé d'API ne quitte jamais l'appareil, aucune photo ne sort sans un geste, zéro collecte.
- Un nouveau flux sortant change dans la **même PR** la politique (`confidentialite/fr.md` et `en.md`) et les réponses « Sécurité des données » de la fiche.
- L'IA propose, l'utilisateur valide : rien ne s'enregistre sans l'écran de validation.
- Le jeu récompense le fait de noter et d'être dans sa fourchette, **jamais de manger moins**. Aucun point, palier ni message ne félicite un déficit plus grand.
- Une nouveauté visible dans une version a sa page `Novelty` (`domain/.../opening/Novelty.kt`). Une version de corrections n'en a pas.
- Un traitement par lots dont le résultat est le même pour tout le monde devient une tâche d'outillage dont la sortie est versionnée (CSV relisible), pas un écran.

**Code**
- `:domain` n'importe rien d'Android. Un `:feature` ne voit que des cas d'usage et des ports.
- Ports étroits, sans exception (issues en types fermés), `Flow` pour lire, `suspend` pour écrire. Le temps, les fils et les identifiants passent par `Clock`, `DispatcherProvider` et `IdGenerator`. Pas de port « au cas où ».
- Aucune règle métier ni `Context` dans un `ViewModel` : un calcul qui mérite un test va dans `:domain`.
- Couleurs seulement dans `:core:designsystem`. La couleur ne porte jamais seule une information.
- Versions seulement dans `gradle/libs.versions.toml`.
- Room : migrations explicites, testées sur des données, jamais destructives. `NULL` veut dire inconnu, jamais zéro. Changer le contenu de `ciqual.db` incrémente `CiqualDatabase.REVISION`.
- Les seuils detekt ne se relèvent jamais : on découpe selon ce que les choses sont (voir `docs/developpement.md#analyse-statique`).

**Textes**
- `strings.xml` s'édite à la main, jamais par script. Anglais dans `values/`, français dans `values-fr/`, toujours les deux dans le même commit.
- On tutoie en français, l'anglais est familier, et les deux restent courts. La politique de confidentialité et le site gardent le « vous ».
- Aucune chaîne en dur dans une composable.

**Tests**
- Jamais de test sur la valeur d'un texte affiché (`strings.xml`, fiche, politique). Désigner un élément par `testTag` ou par sa sémantique. Pas de test d'image : ils figent les textes.
- Un port à deux implémentations a un seul jeu de cas joué sur les deux (contrat).
- Planchers Kover dans `check` : `:domain` 95 %, l'ensemble 75 %. Mutation (PIT) sur `:domain` en CI.
- Un mutant qui survit parce que la règle est hors de portée d'un test : supprimer ce qui pouvait diverger (le doublon) plutôt qu'ajouter une infrastructure de test.

**Documentation**
- KDoc : le pourquoi non évident et les pièges, en 1 à 4 lignes. Jamais d'historique, jamais de redite du code.
- `docs/` change dans la même PR que le code qu'il décrit. Pas de journal de décisions, pas de nouveau `.md` sans demande.
- KDoc et `docs/` en français accentué ; commentaires `//`, messages de commit et sorties de console en ASCII sans accents.

**Secrets**
- Aucune clé d'API tapée, écrite ou versionnée. `.env`, `keystore.properties`, `*.jks`, `local.properties` restent hors de git.

## Git

- Une branche depuis `origin/main` à jour, nommée `type/sujet-en-francais` (`feat/`, `fix/`, `docs/`, `test/`, `chore/`, `ci/`), puis push et `gh pr create` vers `main`. **Jamais** de fusion locale dans `main` ni de push sur `main`.
- Commits : `type(portée): phrase courte` en français ASCII, qui dit ce qui change pour l'utilisateur ou pour le code.
- La CI (`.github/workflows/ci.yml`) juge chaque PR : `check assembleDebug`, mutation, scripts Python de la fiche, actionlint.

## Pièges en plus de ceux de `docs/developpement.md`

- **`NoSuchMethodError` ou référence non résolue que le source n'explique pas**, typiquement après l'ajout d'un paramètre par défaut : la compilation incrémentale n'a pas recompilé les appelants. `./gradlew clean` complet **avant** de relire le code (un `:module:clean` ne suffit pas).
- **Des classes de test supprimées qui tournent encore** : le cache de build les rend. `--no-build-cache --no-configuration-cache`.
- **`lintAnalyze*` qui plante** (`androidx/navigation/lint/UtilKt`, même sur `main` intact) : démon périmé. `./gradlew --stop` puis relancer.

## Compte rendu

Dire ce qui a été fait, la preuve lancée (commande et résultat), puis **ce que le vert ne prouve pas** : ce qui s'affiche, et ce qu'un vrai téléphone fait. Une vérification sur émulateur se dit, avec la version d'Android, et toujours avec `adb -s <appareil>`.
