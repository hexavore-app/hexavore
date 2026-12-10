# Intelligence artificielle

L'IA a **un seul rôle** : transformer une photo ou une phrase en une liste d'aliments avec leurs quantités. **Elle ne calcule pas les macros** : c'est la résolution ([aliments.md](aliments.md#résolution--du-texte-de-lia-à-un-aliment)) qui les tire de bases traçables. Deux analyses de la même assiette donnent donc les mêmes calories, chaque chiffre dit d'où il vient, et la réponse reste courte.

## Le contrat

```kotlin
fun interface FoodRecognizer {
    suspend fun recognize(input: RecognitionInput): RecognitionOutcome
}
```

- `RecognitionInput` : `Photo(jpeg, note)` ou `Text(description)`. Photo et texte suivent le même chemin, le même écran, les mêmes tests.
- `RecognitionOutcome` : `Recognized(recognition)` ou `Failed(AiError)`. Pas de `kotlin.Result` : ces échecs sont attendus, et aucun port ne lève d'exception.
- Chaque `RecognizedItem` porte un libellé, une quantité, une `EstimatedUnit` (`G`, `ML`, `PIECE`, `SLICE`, `TBSP`, `TSP`, `BOWL`, `PLATE`, `GLASS`), un poids total estimé (`grams`, qui peut valoir `null`) et une confiance dans `[0, 1]`.

`EstimatedUnit` n'est pas le `QuantityUnit` du journal : « un bol » ne pèse rien tant que la résolution n'a pas décidé ce que pèse un bol.

## Fournisseurs

Six implémentations, choisies à l'exécution par `FoodRecognizerFactory`.

| Fournisseur | Statut | Sortie structurée | Outils |
|---|---|---|---|
| **Google Gemini** | proposé en premier (palier gratuit) | `responseSchema` | oui |
| **Anthropic Claude** | proposé | `output_config.format` | oui |
| OpenAI | en réserve | `json_schema` | — |
| DeepSeek, Mistral | en réserve | `json_object` | — |
| Compatible OpenAI (URL libre) | en réserve | `json_object` | — |

**En réserve** (`ProviderStatus.SUSPENDED`) : le code existe et passe ses tests, mais n'a jamais été essayé sur un vrai compte. Ces fournisseurs n'apparaissent pas à l'écran. Il suffit de changer leur statut pour qu'ils reviennent.

**Ajouter un fournisseur** : une classe qui implémente `ProviderRecognizer` (qui reçoit la configuration, puisque la clé change pendant que l'objet vit), une entrée dans `AiProvider`, une branche dans le `when` de la fabrique. Ce `when` est voulu : une branche oubliée **ne compile pas**, alors qu'une liaison Hilt oubliée planterait sur un téléphone. S'il faut une quatrième étape, c'est que l'abstraction fuit.

## Les prompts

Dans `integration/ai/src/main/assets/prompts/`, un fichier par usage, par langue et par version : `extract` (la reconnaissance), `estimate` (le repli de la résolution), `deep` (l'analyse approfondie). Un test tient égales les versions déclarées et les fichiers présents. **Le prompt suit la langue du catalogue**, pas celle des écrans : il doit demander des libellés que la table sait apparier. La version utilisée est enregistrée avec chaque analyse.

Ce qu'ils demandent, en substance :

- identifier les aliments et boissons visibles, avec leur quantité, et ne rien inventer ;
- décomposer un plat composé en ingrédients principaux ;
- **le texte de l'utilisateur fait foi**, l'image le complète ; un libellé nomme un aliment, pas une espèce ;
- `quantity` est un nombre d'unités, et `grams` le poids total de la ligne ;
- aucun aliment sous 5 g : en dessous, c'est une erreur d'échelle ;
- le schéma d'estimation exige les six valeurs, chacune pouvant valoir `null` : un champ facultatif serait un champ que le décodage contraint laisse vide par défaut.

**Réglages d'appel.** Pas de `temperature` (les modèles Claude actuels la refusent ; la régularité vient du schéma). Le raisonnement reste actif, à l'effort le plus bas, et `effort` n'est envoyé qu'aux modèles qui le connaissent. `max_tokens` est large : il plafonne raisonnement et réponse ensemble.

## Ce qu'on relit

Un prompt demande, il n'oblige pas.

- **Parseur commun** : on extrait le premier bloc `[...]` ou `{...}` équilibré **qui se décode** (une accolade dans une phrase d'introduction ne détourne pas la lecture ; les délimiteurs dans une chaîne ne comptent pas), puis un décodage tolérant, puis une validation métier (quantité > 0, libellé non vide, unité inconnue → `PIECE`, confiance ramenée dans `[0, 1]`). Une ligne mal formée est écartée **seule**.
- **`PlausibleLine`** : une masse sous 5 g, ou des valeurs toutes à zéro, marquent la ligne comme estimée. Elle est marquée, pas supprimée : on corrige une ligne visible en deux taps, alors qu'une ligne disparue laisse un plat incomplet sans le dire.
- Une réponse illisible rend `Unparseable` (on réessaie), une réponse vide rend `NothingRecognized` (il faut une meilleure photo).

## Analyse approfondie

C'est un réglage, éteint par défaut, qui ne fonctionne qu'avec les fournisseurs qui savent appeler des outils (Gemini et Claude). Si un autre fournisseur est actif, la case se grise sans s'éteindre. Le modèle **interroge le catalogue et choisit lui-même la fiche**, au lieu que notre score choisisse à sa place.

- Deux outils : `chercher_aliments` (des libellés, jusqu'à six fiches par libellé) et `rendre_le_repas` (la réponse, chaque ligne portant la `reference` choisie). La réponse passe par un outil parce que rien ne garantit qu'un schéma forcé se combine avec les appels d'outils.
- Un seul appel d'outil par tour ; trois recherches au plus, puis un tour pour conclure.
- **Le tour du modèle repart tel quel**, en JSON brut, jamais reconstruit depuis nos types : Gemini signe ses appels d'outils, Anthropic ses blocs de raisonnement, et un tour reconstruit perd ces signatures.
- **L'analyse ordinaire reste le filet** : une boucle qui échoue (réponse en texte, aucune conclusion, outils refusés) retombe sur le chemin ordinaire. On ne réessaie pas quand le réseau est absent, que la clé est refusée ou que le quota est épuisé.
- Les deux dialectes diffèrent (`functionDeclarations` et une réponse **objet** chez Gemini, une chaîne chez Anthropic) et ont été relevés dans leur documentation, pas devinés.

## Les clés

- **Stockage** : le Keystore d'Android en direct. Une clé `AES256-GCM` générée dans le trousseau, adossée au matériel si possible, chiffre la clé d'API, et le chiffré va dans des préférences ordinaires. `security-crypto` est déprécié. Seule la clé est chiffrée. Un chiffré que le trousseau ne sait plus ouvrir se lit comme « aucune clé ».
- **Jamais journalisée** : un intercepteur masque `Authorization`, `x-api-key`, `x-goog-api-key`.
- **Jamais sauvegardée** : ni dans l'export, ni dans la sauvegarde système.
- **Jamais affichée en clair**, et **aucun intermédiaire** : l'appel part du téléphone vers le fournisseur.
- Le bouton **Tester** lance une vraie reconnaissance (même prompt, même schéma, même parseur) : un appel allégé pourrait réussir là où l'analyse échoue.
- « Obtenir ma clé » mène au guide de la clé Gemini.

## Coût et confidentialité

L'utilisateur paie ses appels. Un compteur local par fournisseur compte les appels et les tokens, sans estimation en euros : un tarif relevé un jour vieillit sans prévenir. Une photo est réduite à 1 024 px en JPEG 80 et envoyée seule. Chaque analyse est indépendante, sauf en analyse approfondie où chaque tour renvoie toute la conversation. Le repli d'estimation est groupé en un seul appel.

Avant la première photo, l'écran dit une fois qu'elle part chez le fournisseur choisi, avec la clé de l'utilisateur, et renvoie vers la politique de ce fournisseur. L'image en route est écrite dans `cacheDir` puis supprimée dans un `finally`. Un balayage au démarrage retire les restes d'un processus tué, sauf une prise de moins d'une heure, qu'Android a pu tuer pendant que l'appareil photo était ouvert.

**Signaler une proposition.** Sur l'écran d'édition qui suit une analyse, un bouton prépare un courriel avec l'échange entier (corps complets, photo comprise) pour signaler une proposition fausse ou choquante. Rien ne part sans que l'utilisateur l'envoie.

## Erreurs

`AiError` est fermé, et aucun code HTTP n'arrive jusqu'à l'écran : `NoProviderConfigured`, `InvalidKey` (401, 403), `QuotaExceeded` (429), `ProviderBusy` (503, 529), `NoNetwork`, `Timeout`, `VisionUnsupported`, `Unparseable`, `NothingRecognized`, `Server(status)`.

Chaque cas a un message, et la plupart une action (réglages, réessayer, saisie à la main). `ProviderBusy` précise que la clé n'y est pour rien et relance **une** fois après trois secondes, en l'annonçant : un `503` n'est pas facturé. Passé dix secondes d'attente, l'écran nomme l'IA qui fait attendre.

## Limites assumées

Sans repère d'échelle, un modèle voit mal les quantités : d'où la note facultative qui accompagne la photo. Ce qui est caché (l'huile, le sucre d'une sauce) est sous-estimé, et les plats régionaux sont moins bien reconnus. C'est pourquoi la confiance de chaque ligne est visible, la validation obligatoire et chaque valeur modifiable.
