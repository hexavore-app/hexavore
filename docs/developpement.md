# Développement

## Règles de travail

- **Tout passe par une pull request** vers `main` : une branche, un push, la CI. Jamais de fusion locale dans `main`.
- **Le pourquoi vit à côté du code**, dans le KDoc, et l'historique dans git et les pull requests. Pas de journal des décisions : une décision encore vraie se lit dans le code et dans `docs/`, une décision dépassée n'a rien à y faire. `docs/` décrit ce qui **est**, et change dans la même pull request que le code qu'il décrit.
- **Dans le code, on documente pourquoi, jamais quoi.** KDoc obligatoire sur ce qui est public dans `:domain` et sur chaque port. Ailleurs, un nom clair vaut mieux qu'un commentaire.
- **Langue** : KDoc et `docs/` en français accentué ; commentaires `//`, messages de commit et sorties de console en ASCII sans accents.
- **Aucun test ne vérifie la valeur d'un texte affiché** (`strings.xml`, fiche, politique) : le fond des textes doit rester libre. Les tests désignent un élément par `testTag` ou par sa sémantique.
- **`strings.xml` s'édite à la main, jamais par script** : un `replace` mange les apostrophes échappées (`\'`), et c'est `mergeDebugResources` qui échoue, sur des ressources intactes, avec `Invalid unicode escape sequence`. En cas de doute, `git checkout HEAD -- <fichier>` et refaire.
- **Aucune clé d'API** n'est tapée, écrite ou versionnée par un outil. Les tests d'IA réelle lisent la leur dans `.env`, ignoré par git.

## Construire

JDK 17 et le SDK Android. Aucun secret n'est nécessaire pour compiler.

```
./gradlew check          # ktlint, detekt, Android Lint, tests, planchers de couverture
./gradlew assembleDebug
./gradlew installDebug   # installe PAR-DESSUS : une migration Room ou la recopie de
                         # ciqual.db ne s'éprouvent que sur une base déjà présente
```

Toutes les versions sont dans `gradle/libs.versions.toml`, aucune dans un `build.gradle.kts`.

## Tests

| Niveau | Où | Outil |
|---|---|---|
| Unitaires JVM | `:domain`, mappeurs, parseurs, `ViewModel` | JUnit 5 |
| Adaptateurs Android | base, préférences, rappels, rapports | Robolectric (JUnit 4, via `junit-vintage`) |
| Écrans | chaque écran des `feature.*`, les composants de `:core:designsystem` | Compose sous Robolectric, aides de `:core:ui-testing` |
| Contrats | un jeu de cas sur l'implémentation Room **et** la mémoire | voir [architecture.md](architecture.md#ports-et-adaptateurs) |
| Instrumentés | `:app/src/androidTest`, sur le vrai graphe | UiAutomator, émulateurs gérés par Gradle |

**Couverture** (Kover, dans `check`) : plancher de 95 % des lignes sur `:domain`, 75 % sur l'ensemble. Rapport : `./gradlew :koverHtmlReportHexavore`.

**Les tests d'écrans** jugent trois choses : chaque état du modèle s'affiche, chaque geste appelle la bonne action, et chaque élément actionnable est accessible. `assertAccessible` (`:core:ui-testing`) le vérifie sur tout l'écran : un nom pour le lecteur d'écran, un rôle, une cible d'au moins 48 dp. Une exemption se passe par testTag, avec sa raison écrite à côté : elle ne vaut que pour une cible qu'agrandir déplacerait de plus que quelques dp. `setEcran` monte l'écran dans le thème de l'application, `Appels` et `Compteur` relèvent ce que les rappels ont reçu.

**Ce qui doit être couvert sans exception** : le parseur CIQUAL (`traces`, `<`, `-`, virgule), chaque garde-fou de l'objectif et l'exemple complet de [nutrition.md](nutrition.md), les conversions d'unités, la correspondance Open Food Facts (kJ seuls, champs absents), la robustesse du parseur d'IA, la chaîne complète des migrations sur une base peuplée, l'aller-retour export-import, et la frontière de minuit, changement d'heure compris.

**Parcours qui ne doivent jamais casser** : (1) onboarding → objectifs affichés ; (2) recherche → ajout → totaux du jour ; (3) correction d'une ligne → totaux à jour ; (4) jour passé → ajout → retour à aujourd'hui ; (5) export → effacement → import → état identique.

**Les parcours 3, 4 et 5** sont `ParcoursJourneyTest`. Ils jugent les totaux par le vrai graphe (`JourneyGraph`), et lisent le chiffre restant et le champ de quantité par leur testTag : `MainActivity` expose les testTags à UiAutomator comme identifiants de ressource. L'export et l'import ne passent pas par le sélecteur de documents : le test lui répond d'avance avec un fichier du cache.

```
./gradlew :app:bornesGroupDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=app.hexavore.ParcoursJourneyTest
```

**Le tour d'écrans** (`AppJourneyTest`) ouvre chaque écran sur **chaque version d'Android** de la matrice et ne juge qu'une chose : est-ce que ça s'ouvre. Un appel Java 9 compilait, passait l'analyse statique, et fermait l'application sous Android 11. La matrice est déclarée dans `app/build.gradle.kts` (API 26 à 36) ; Gradle télécharge et crée ses émulateurs.

```
./gradlew :app:matriceGroupDebugAndroidTest   # toutes les versions, ~20 min
./gradlew :app:bornesGroupDebugAndroidTest    # API 26 et 36 seules
```

**L'IA réelle se vérifie à part.** `IaJourneyTest` appelle vraiment Gemini. La clé se pose dans `.env` à la racine (modèle : `.env.example`, ignoré par git), et ces tests ne tournent qu'avec `-Pia` : la matrice les écarte, ils consomment le quota de la clé.

```
./gradlew :app:api36DebugAndroidTest -Pia
```

`tooling/revue-versions/` fait la même chose sur des AVD locaux, avec une installation neuve et le journal des plantages à chaque version.

**Les scripts de la fiche** ont leurs tests, en `unittest` et sans dépendance : `bootstrap_db.py` doit suivre le dernier schéma Room, et l'archive de `demo_data.py` le format d'import, champs lus dans `SnapshotDto.kt`. L'import ignore un champ inconnu et rabat un instant illisible sur 1970 : une faute dans le script fausserait les captures sans faire échouer quoi que ce soit.

```
python -m unittest discover -s tooling/fiche/tests
```

**Pièges des tests**

- JUnit 4 prend le message **en premier**, JUnit 5 **en dernier**. `assertEquals("message", a, b)` compile des deux côtés.
- Un test Robolectric voit `ciqual.db` grâce à `unitTests.isIncludeAndroidResources = true`.
- Un test qui lit un fichier du dépôt doit le **déclarer en entrée** de sa tâche, sinon Gradle le croit à jour quand seul le fichier a changé.
- Room refuse à la compilation une requête dont un paramètre nommé ne sert plus.
- L'ordre des champs d'un objet JSON ne veut rien dire, celui d'un tableau si : un test déplie le JSON au lieu de comparer des positions de sous-chaînes.
- **Un champ de saisie dans une fenêtre de dialogue ne laisse jamais Compose se poser sous Robolectric** (`AppNotIdleException`), quelle que soit la version d'Android ou de Robolectric essayée. Le contenu d'une telle boîte vit dans son propre composable (`RecordWeightFields`), testé hors de la fenêtre ; l'écran, lui, n'ouvre jamais la boîte dans un test.
- Sous Robolectric, une ligne en bas de fenêtre ou sous une barre ne reçoit pas le toucher simulé : `activeEnBas()` déclenche son action sémantique.
- **Sous Windows, deux cas de `MailReportsTest` sont sautés** : `FileProvider` cherche sa racine avec `/`, et ne reconnaît aucun chemin Windows. La CI les joue.

## Analyse statique

ktlint (style `intellij_idea`, 120 colonnes), detekt (`buildUponDefaultConfig`, seuls les écarts sont dans `config/detekt/detekt.yml`) et Android Lint, tous bloquants. `MissingTranslation` fait échouer `check` sur une chaîne oubliée dans une langue.

Quatre règles maison, dans `build-logic/detekt-rules`, chacune testée :

| Règle | Interdit |
|---|---|
| `HardcodedColor` | une couleur hors de `:core:designsystem` |
| `AndroidImportInDomain` | un import Android dans `:domain` |
| `TimeOutsideClock` | `System.currentTimeMillis()`, `LocalDate.now()`… hors des implémentations de `Clock` |
| `DeprecatedSystemBars` | colorer les barres système ou poser `SHORT_EDGES` dans le code |

detekt analyse **tout** `src`, `debug` et `androidTest` compris.

**Les seuils qui mordent** : `TooManyFunctions` (11, par classe **et** par fichier), `LongMethod` (60 lignes), `ReturnCount` (2), `CyclomaticComplexMethod` (15, et chaque `?:` compte), `MagicNumber` (y compris les arguments d'une énumération), `SwallowedException`. La réponse n'est jamais de relever le seuil :

- sortir du type ce qui n'est pas une capacité de l'objet, en fonctions privées de premier niveau ;
- nommer le repli d'un `?:` répété dans une fonction ;
- nommer une constante de premier niveau ;
- nommer la réduction d'une exception (`offline.toUnreachable()`) au lieu de vider le `catch`.

`./gradlew ktlintFormat` est sûr, mais relire son diff.

## Pièges de Gradle et d'Android

- **Après avoir modifié une règle detekt : `./gradlew --stop`.** Le démon garde l'ancien jar de règles en cache, sans rien dire.
- **Après avoir déplacé un fichier entre jeux de sources** : `rm -rf <module>/build/tmp/kotlin-classes <module>/build/kotlin`.
- **Nouvelle version de schéma Room** : le premier `test` peut échouer sur `FileNotFoundException` (le `N.json` n'est pas encore écrit). Relancer.
- **Pas de `--rerun`** : il régénère `domain.jar` vide, et tout échoue sur `Unresolved reference 'domain'`. Utiliser `cleanTest`.
- **`includeBuild("build-logic")` est déclaré deux fois**, et il le faut : pour les plugins, et pour substituer les règles detekt.
- **Le cache de configuration est actif** : une lambda d'un `build.gradle.kts` ne capture pas l'objet du script.
- **Le cache de build peut retenir un APK amputé**, et `clean` n'y peut rien, puisque le cache vit dans `~/.gradle/caches/build-cache-1`. Symptôme : `NoClassDefFoundError` à l'exécution alors que `check` est vert. Comparer avec `--no-build-cache`, puis nommer l'entrée fautive avec `--info | grep "cache entry for task ':app:mergeLibDexDebug'"` et la supprimer seule. Vérifier la table `class_defs` du dex, pas une recherche de chaîne.
- **Une `value class` ne traverse pas Dagger** (nom décoré invalide) et ne peut pas être un `vararg` : utiliser une `data class` ou une `List`.
- **`encodeDefaults = true` écrit aussi les `null`** : il faut `explicitNulls = false`, sinon un fournisseur reçoit `"text":null` et finit par refuser.
- **`gradlew` reste en `100755`** dans l'index, sinon la CI ne peut pas l'exécuter.

## Sur un appareil

`check` ne prouve ni ce qui s'affiche ni ce qu'un vrai téléphone fait. Un compte rendu de travail dit ce que le vert ne prouve pas.

- Toujours `adb -s <émulateur>` : un téléphone personnel peut être branché.
- **La mort du processus** : remplir l'écran, passer en arrière-plan, `adb shell am kill app.hexavore.debug`, revenir par les récents. La saisie doit être intacte.
- **Une lenteur réseau** : `adb emu network delay 8000`, Wi-Fi coupé (la latence ne touche que les données mobiles).
- **Lire la base** : `adb exec-out run-as app.hexavore.debug cat databases/hexavore.db > hexavore.db`, **avec le `-wal`**. `adb shell` corrompt le binaire. Regarder `PRAGMA user_version`, `integrity_check`, puis les index, qu'aucune validation Room ne vérifie.
- One UI ne s'émule pas : le Remote Test Lab de Samsung prête de vrais appareils.

## Intégration continue

`.github/workflows/ci.yml`, sur chaque pull request et sur `main`, quatre jobs :

- `./gradlew check assembleDebug` ;
- la mutation du domaine (`:domain:pitest`) ;
- les tests des scripts de la fiche, en Python ;
- `actionlint` sur les workflows, avec `shellcheck` sur leurs blocs `run:`.

Après chaque fusion sur `main` seulement, un cinquième : les parcours 3, 4 et 5 sur API 26 et 36 (le groupe `bornes`). Une régression s'y voit après coup, pas sur la pull request.

**Rien d'autre** : le tour d'écrans, les autres tests instrumentés, le bundle signé et les notes de version se font à la main. Ce fichier décrit ce que la CI fait, pas ce qu'on souhaiterait qu'elle fasse.

`politique.yml` demande au site de se republier quand `confidentialite/` change.

## Livrer

**Identité.** `applicationId = app.hexavore`, définitif : le changer crée une autre application sur le Play Store. Le nom affiché et les paquets Kotlin, eux, se changent.

**Version.** SemVer pour `versionName`, `versionCode` entier croissant, tous deux écrits à la main dans `gradle/libs.versions.toml`. Un code téléversé est consommé pour toujours, même sur une release supprimée.

**Signature.** `keystore.properties` à la racine (modèle : `keystore.properties.example`) dit où est la clé de téléversement. Lui et le trousseau sont ignorés par git. Sans lui, `bundleRelease` rend un bundle **non signé**, que le Play Store refuse : la CI compile sans clé. Écrire les chemins avec `/`, même sous Windows. La clé d'application est détenue par Google (Play App Signing) ; perdre la clé de téléversement se règle avec le support.

**La release.**

1. La pull request de version est fusionnée, CI verte.
2. `./gradlew clean check bundleRelease` depuis `main`.
3. **Ce que le Play Store relève est vérifié par le build** : `verifyReleaseBundle` suit `bundleRelease` et le fait échouer si le bundle appelle `Window.setStatusBarColor`, `setNavigationBarColor` ou `setNavigationBarDividerColor`, écrit `layoutInDisplayCutoutMode = 1`, ou si le mapping garde `EdgeToEdgeApi`. Il passe par le `dexdump` du SDK et dit « Bundle vérifié » quand il n'a rien trouvé.
4. Dans la Console : téléverser, coller les notes de version (fr-FR, fr-CA, en-GB, en-US) depuis [`tooling/fiche/fiche-play-store.md`](../tooling/fiche/fiche-play-store.md), déploiement progressif.

Les notes de version s'écrivent pour des utilisateurs : « Le scan reconnaît les codes-barres à 8 chiffres », pas « refactor du BarcodeAnalyzer ». Les captures de la fiche se fabriquent avec `tooling/fiche/` (voir son README).
