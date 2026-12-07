# Hexavore

Suivi alimentaire pour Android. Libre, gratuit, sans compte, sans publicité, sans télémétrie. [Sur le Play Store](https://play.google.com/store/apps/details?id=app.hexavore).

On note ce qu'on mange en quelques secondes — code-barres, photo de l'assiette, recherche dans 3 484 aliments, ou une phrase en français ou en anglais — et l'application tient six compteurs : **calories, protéines, glucides, sucres, lipides, fibres**.

Pas de serveur. Les appels aux modèles d'IA partent du téléphone, avec **votre** clé, vers le fournisseur que vous avez choisi. Le journal reste sur le téléphone et s'exporte dans un fichier lisible.

## Construire

JDK 17 et le SDK Android. Aucune clé ni aucun compte n'est nécessaire.

```
./gradlew check          # ktlint, detekt, Android Lint, tests
./gradlew assembleDebug
./gradlew installDebug
```

Kotlin · Jetpack Compose · Room · Hilt · CameraX + zxing-cpp · Retrofit · WorkManager · minSdk 26, targetSdk 36.

## Documentation

| Document | Contenu |
|---|---|
| [Produit](docs/produit.md) | L'intention, ce que fait l'application, les contraintes fermes, ce qu'elle ne fait pas. |
| [Nutrition](docs/nutrition.md) | Formules, garde-fous, répartition des macros, ajustement hebdomadaire. |
| [Aliments](docs/aliments.md) | CIQUAL, Open Food Facts, recherche, résolution d'une proposition d'IA, licences. |
| [IA](docs/ia.md) | Le contrat, les fournisseurs, les prompts, l'analyse approfondie, les clés. |
| [Données](docs/donnees.md) | Invariants du modèle, migrations, export, ce qui sort de l'appareil. |
| [Interface](docs/interface.md) | Couleurs, objectifs et limites, mouvement, accessibilité. |
| [Architecture](docs/architecture.md) | Modules, ports et adaptateurs, langue, choix structurants. |
| [Développement](docs/developpement.md) | Règles de travail, tests, analyse statique, pièges, CI, livraison. |

La politique de confidentialité est dans [`confidentialite/`](confidentialite/), la fiche du Play Store dans [`tooling/fiche/`](tooling/fiche/).

## Licence

Copyright © 2026 Charly Flu. Code sous **GPL-3.0**.

Les données ont leurs propres licences, créditées dans l'écran « À propos » :

- **CIQUAL 2025** — ANSES, Licence Ouverte Etalab 2.0.
- **Open Food Facts** — contributeurs Open Food Facts, ODbL 1.0.
