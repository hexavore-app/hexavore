# Architecture

## Le principe

Le métier ne connaît personne, et tout le monde connaît le métier.

```
   :feature:*                Compose + ViewModels
        │ dépend de
        ▼
   :domain                   Kotlin pur : modèles, règles, cas d'usage, PORTS
        ▲
        │ implémente
   :data:* · :integration:*  ADAPTATEURS
```

`:domain` est un module Kotlin/JVM, pas Android : il **ne peut pas** importer Room, Retrofit ou Compose, Gradle le refuse, et la règle detekt `AndroidImportInDomain` le redit avec un message. C'est ce qui permet de tester toute la logique métier en millisecondes, sans émulateur. Un `:feature` ne voit que des cas d'usage et des ports, jamais un adaptateur. `:app` assemble le graphe Hilt et la navigation.

## Modules

| Module | Rôle |
|---|---|
| `:app` | Application, graphe Hilt, navigation. En `debug`, un point d'entrée qui sert aux tests instrumentés. |
| `:domain` | Modèles, ports, règles, cas d'usage. Aucune dépendance Android. |
| `:core:common` | Les implémentations qui lisent le système : `Clock`, `DispatcherProvider`, `IdGenerator`, langues du système. |
| `:core:designsystem` | Thème, couleurs, mouvement, composants Compose ([interface.md](interface.md)). |
| `:core:ui` | Ce qu'un écran partage sans être du dessin, dont `FormMemory` : une saisie qui survit à la mort du processus. |
| `:core:media` | Appareil photo du système, galerie, réduction JPEG. |
| `:core:database` | Room, migrations, schémas exportés, et `ciqual.db` en lecture seule. |
| `:core:testing` | Les implémentations en mémoire des ports, et les décors partagés. |
| `:core:ui-testing` | Ce que partagent les tests d'écrans : montage dans le thème, relevé des rappels, contrôle d'accessibilité. |
| `:data:diary` · `food` · `profile` · `progress` · `settings` · `backup` | Journal et photos · catalogue · profil, pesées, objectifs · ce que la progression fige · clés chiffrées et réglages · export, import, effacement. |
| `:integration:openfoodfacts` · `scanner` · `ai` · `reminders` · `reports` | Open Food Facts · caméra et zxing-cpp · les six fournisseurs · rappels planifiés · rapports par courriel. |
| `:feature:home` · `entry` · `search` · `scan` · `capture` · `weight` · `progress` · `settings` · `onboarding` | Un module par écran ou groupe d'écrans. `entry` est l'écran de validation où convergent tous les modes de saisie. |
| `:tooling:ciqual-import` | Construit `ciqual.db`. N'entre dans aucun APK. |

`build-logic` est un **build inclus**, pas un module : il porte les plugins de convention (`hexavore.*`, des classes Kotlin), et les règles detekt maison. Son code tourne dans Gradle, pas sur un téléphone.

**Un module = une raison de changer.** Si deux modules changent toujours ensemble, on les fusionne. Un module naît quand il a un fichier à contenir.

## Ports et adaptateurs

- **Ports étroits.** Pas de `FoodRepository` fourre-tout : `FoodLookup`, `BarcodeLookup`, `FoodSearch`, `RecentFoods`, `FavoriteFoods`, `FoodStore`, `FoodUsage`… Un même adaptateur en implémente plusieurs ; la séparation paie chez les **appelants**, dont les tests n'ont besoin que d'une fonction.
- **Un port se place là où sa donnée se dérive.** `FoodCitations` (combien de fois une fiche est citée) est un port du catalogue implémenté par `:data:diary`, parce que le compte vient du journal. Un port qu'on ne peut pas doubler honnêtement est un port mal placé.
- **Aucune exception dans un port.** Les issues attendues sont des types fermés (`RecognitionOutcome`, `AiError`, les trois issues de `ProductSource`). Une implémentation qui lèverait là où une autre rend une valeur casserait chaque appelant.
- **Lire, c'est observer.** Ce qui s'affiche est un `Flow` (Room notifie à l'invalidation). Écrire, c'est `suspend`.
- **Le temps, les fils et les identifiants sont des ports** (`Clock`, `DispatcherProvider`, `IdGenerator`) : sans eux, la moitié de la logique (jours, semaines, tendances) serait intestable. La règle detekt `TimeOutsideClock` interdit de lire l'horloge ailleurs.
- **Les extensions prévues** sont un fournisseur d'IA ([ia.md](ia.md#fournisseurs)), une destination de sauvegarde (`BackupTarget`) et une politique de répartition des macros (`MacroDistributionPolicy`). On n'ajoute pas de port « au cas où ».

**Tests de contrat.** Tout port qui a deux implémentations (Room et mémoire) est éprouvé par **un** jeu de cas exécuté sur les deux : `FoodCatalogContract`, `DiaryContract`, `FavoriteDishContract`, `ProfileStoreContract`, `AiCredentialsContract`, `SelectedDayContract`. Ils vivent dans le module de l'adaptateur, pour voir Room. Le faux plus indulgent que le vrai est le défaut qu'ils empêchent. `firstAfter` (`:core:testing`) affirme ce qu'un flux **ré-émet** après une écriture, pas ce qu'une relecture trouve.

## Langue

Ce que les ressources Android ne peuvent pas porter (la colonne de libellés de l'ANSES, les articles, les pluriels, les mots de portion, les prompts, le champ demandé à Open Food Facts) passe par `ContentLanguage`, dans `:domain`. Les endroits qui la lisent sont des `when` **sans `else`** : une troisième langue ne compile pas tant qu'elle n'a pas tout cela.

La langue appliquée est celle de la plateforme (`values-fr/`, et depuis Android 13 le réglage par application). `:data:settings` la pose. C'est le seul réglage dont la vérité n'est pas chez nous, et c'est pourquoi il ne voyage pas dans l'export.

## Présentation

Un `ViewModel` par écran, qui expose un `StateFlow` d'état et reçoit des événements. Aucun `Context` dans un `ViewModel`, et aucune règle métier : si un calcul mérite un test, il va dans `:domain`. Les composables sont sans état, et ce qui doit survivre à la mort du processus passe par `SavedStateHandle` ou `FormMemory`. Navigation Compose, avec l'écran de validation qui ignore d'où vient son brouillon.

## Choix structurants

| Choix | Pourquoi | Ce qu'il coûte |
|---|---|---|
| Kotlin natif et Compose | Caméra, Keystore, interface animée : tout le sensible est natif. | Pas d'iOS sans réécrire l'interface (`:domain` resterait). |
| CIQUAL embarqué, Open Food Facts en ligne | Recherche instantanée hors-ligne, et les codes-barres d'une base libre. | Quelques Mo d'APK. |
| L'IA extrait, la base calcule | Résultats reproductibles et sourcés. | Une étape de résolution à maintenir. |
| Aucun serveur | Rien à héberger, payer ou faire fuiter. | Pas de synchronisation ; chacun apporte sa clé. |
| Un seul binaire, celui du Play Store | Rien ne justifiait des variantes de distribution. | Un lien de don, s'il vient, devra être absent du binaire publié, pas masqué. |
| Version écrite à la main | `versionName` et `versionCode` dans `gradle/libs.versions.toml`, chaque code commenté : un code téléversé ne se reprend jamais. | Une ligne à ne pas oublier. |
| GPL-3.0 | Un logiciel de santé libre doit le rester. | Interdit un fork fermé. |
| Chaîne Gradle | AGP 8, Kotlin 2.0 et detekt 1.23. detekt 2.0 n'est pas stable, et les règles maison en dépendent. | AGP 9 attend detekt 2.0. |
