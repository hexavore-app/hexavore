# Aliments : sources, recherche, résolution

| Source | Rôle | Accès | Licence |
|---|---|---|---|
| **CIQUAL 2025** (ANSES) | Aliments et plats génériques | `ciqual.db`, embarquée | Licence Ouverte Etalab 2.0 |
| **Open Food Facts** | Produits emballés, par code-barres | API + cache local permanent | ODbL 1.0 |
| **Aliments personnels** | Ce que l'utilisateur crée | Base locale | — |

Les deux sources publiques se complètent : chercher « lasagnes » dans Open Food Facts rend quarante barquettes de marque, tandis que CIQUAL a la lasagne mais aucun code-barres.

## CIQUAL

3 484 aliments, **dans les deux langues** : l'ANSES publie `alim_nom_eng` sur toutes ses lignes. Dans `ciqual.db`, la langue est une ligne (`ciqual_name`, une par aliment et par langue), pas une colonne : une troisième langue n'ajoute que des lignes.

| Champ | Colonne CIQUAL |
|---|---|
| `kcal100` | `Energie, Règlement UE N° 1169/2011 (kcal/100 g)` |
| `protein100` | `Protéines, N x facteur de Jones (g/100 g)` |
| `carb100` | `Glucides (g/100 g)` |
| `sugar100` | `Sucres (g/100 g)` |
| `fat100` | `Lipides (g/100 g)` |
| `fiber100` | `Fibres alimentaires (g/100 g)` |

### Construire `ciqual.db`

`:tooling:ciqual-import` lit les archives de l'ANSES dans `tooling/ciqual/` et écrit `core/database/src/main/assets/ciqual.db`. Source et base générée sont versionnées : sans la base, un clone donnerait une application vide. L'empreinte SHA-256 vérifiée (`SOURCE.sha256`) est celle de la **source**, une base SQLite n'étant pas reproductible à l'octet près.

Les tâches ne sont branchées sur aucun cycle de vie : on les lance quand l'ANSES publie, ou quand une table écrite à la main change.

| Fichier de `tooling/ciqual/` | Ce qu'il porte |
|---|---|
| `servings.csv` | Les portions nommées (« 1 pomme moyenne », 150 g). |
| `common-names-{fr,en}.csv` | Les noms sous lesquels on demande une fiche (« riz » → riz blanc cuit). |
| `short-names-fr.csv` | Les titres courts affichés à la place du libellé long. |
| `completions.csv` | Les teneurs que CIQUAL n'a pas, complétées par un modèle. |

Tous sont écrits ou relus à la main, et **l'import est sévère** : code inexistant, poids nul, doublon, seconde portion par défaut, nom qui désignerait deux fiches… arrêtent l'import en nommant la ligne. Une contribution mal formée doit échouer à la relecture, pas disparaître.

Une colonne ajoutée à `ciqual.db` ne demande pas de migration, mais demande d'incrémenter `CiqualDatabase.REVISION` : c'est ce qui force la recopie sur un appareil déjà installé.

### Les valeurs textuelles

CIQUAL n'est pas un fichier de nombres. `CiqualValueParser` a trois issues : une valeur, l'inconnu, et ce qu'il ne sait pas lire.

| Brut | Lu | |
|---|---|---|
| `12,5` | `12.5` | virgule décimale |
| `traces` | `0.0` | présence négligeable |
| `< n` | `n / 2` | le seuil est quelconque : 250 seuils distincts dans l'édition 2025 |
| `-`, `NC`, vide | `null` | inconnu — **jamais zéro** |
| autre chose | **échec de l'import** | une convention nouvelle ne doit effacer ni inventer une colonne en silence |

**`null` n'est pas `0`**, nulle part dans l'application : l'interface affiche « — », et un total qui contient un inconnu se dit incomplet.

### Teneurs complétées

Les trous de CIQUAL sont comblés par `completions.csv`, rangé dans des colonnes **distinctes** des mesures (`*_100_est`). Mêlées, un nouvel import écraserait les complétions ou les prendrait pour des mesures. La lecture préfère la mesure, et une valeur complétée se signale comme estimée. **L'énergie n'est jamais complétée.**

## Recherche

**FTS4, tokenizer `simple`**, sur une colonne `name_search` normalisée à l'import : décomposition Unicode, diacritiques retirés, ligatures défaites, minuscules, ponctuation devenue espace. « creme brulee » trouve « crème brûlée ». FTS5 et `remove_diacritics 2` n'existent pas sous minSdk 26 ; la normalisation (`SearchText.normalise`) est la même à l'import et à la saisie.

La requête part au **2ᵉ caractère, après 120 ms** sans frappe. Le catalogue local (OFF et personnels, quelques centaines de fiches) se cherche par `LIKE` sur `name_search`.

**Le classement** (`FoodRanking`) :

- un nom qui **est** la requête passe devant un nom qui commence par elle comme mot, qui passe devant un nom qui commence par ses lettres (« lait » avant « laitue »), qui passe devant le reste ;
- à proximité égale, le nom le plus court gagne, et ce qui a déjà été mangé remonte ;
- une fiche est jugée sur **le meilleur de ses noms** : libellé ou nom courant, si celui-ci nomme la requête. « café » rend ainsi le café prêt à boire, et non le café moulu à 341 kcal ;
- le classement porte sur **toutes** les correspondances, et la borne coupe **après** (30 à l'écran, 20 pour l'IA, 6 en analyse approfondie).

Une recherche dans Open Food Facts par nom se demande d'un tap, depuis la dernière ligne des résultats.

### Portions

CIQUAL ne donne que des valeurs pour 100 g ; personne ne pèse une pomme. `servings.csv` est le point d'entrée le plus simple pour contribuer sans écrire de Kotlin. Un aliment sans portion déclarée propose 100 g.

## Open Food Facts

```
GET https://world.openfoodfacts.org/api/v2/product/{code}.json?fields=…
```

- **Le code est mis sous forme canonique avant l'appel** (UPC-A complété en EAN-13, clé de contrôle vérifiée), et c'est lui qui est enregistré : sinon le second scan ne retrouve pas le cache.
- **`User-Agent` obligatoire** : `Hexavore/<versionName> (github.com/hexavore-app/hexavore)`, posé par un intercepteur. C'est le seul moyen pour Open Food Facts de joindre l'auteur d'un client qui se comporte mal.
- **Retrait exponentiel** sur `429` et `5xx`, trois tentatives, dans la fonction suspendue (avec `delay`, éprouvable en temps virtuel) et non dans un intercepteur.
- Le port distant (`ProductSource`) rend trois issues — trouvé, inconnu, injoignable — et aucune exception.

| Champ | Chemin JSON | Absent |
|---|---|---|
| nom | `product_name_<langue>`, sinon `product_name` | bloquant |
| marque | `brands`, première valeur | toléré |
| énergie | `energy-kcal_100g`, sinon `energy_100g` ÷ 4,184 | toléré |
| macros | `proteins_100g`, `carbohydrates_100g`, `sugars_100g`, `fat_100g`, `fiber_100g` | toléré — les fibres manquent souvent |
| portion | `serving_quantity`, sinon `serving_size` lu | toléré |

Si `energy-kcal_100g` existe, il fait foi : on ne convertit que depuis les kilojoules. Une fiche incomplète se crée quand même ; l'écran de validation montre les trous.

**Cache.** Toute fiche récupérée entre dans `food` (`source = OFF`) et n'en sort plus ; la date de récupération est posée par le client. Un produit absent (un sur dix en France, bien davantage hors d'Europe) se crée à la main et **garde son code-barres** : il devient scannable.

## Aliments personnels

Créés depuis la recherche, un scan infructueux ou les réglages. Prioritaires dans les résultats : ce qu'on a pris la peine de saisir est ce qu'on mange. Les supprimer n'efface aucun repas, dont les valeurs sont figées.

## Résolution : du texte de l'IA à un aliment

L'IA rend `{ « jus d'orange », 200, ML }` ; `NutritionResolver` en tire des macros.

1. **Normalisation** : celle de l'index, plus les **articles de tête** retirés (les deux recherches sont conjonctives : un article rendrait une réponse vide). Les pluriels ne sont retirés qu'en **second essai**, si le premier n'a rien rendu : 32 % des libellés en portent (« haricots verts »).
2. **Candidats** sur les trois sources, pondérés : déjà consommé × 1,5 ; personnel × 1,3 ; CIQUAL × 1,0 ; produit OFF en cache × 0,8 — « riz » doit tomber sur le riz, pas sur un paquet scanné il y a trois mois.
3. **Décision**, sur le score de `FoodRanking` ramené dans `[0, 1]` (le même qui trie la recherche) : **≥ 0,75** automatique ; **0,40 à 0,75** retenu mais signalé, avec jusqu'à trois alternatives elles-mêmes ≥ 0,40 ; **< 0,40** aucune correspondance. Ces seuils n'ont été calibrés contre rien d'autre que l'usage.
4. **Repli** : les lignes sans correspondance partent en **un seul** appel groupé qui estime leurs valeurs pour 100 g. Le résultat est marqué estimé, et n'entre jamais dans le catalogue partagé. Cet appel se fait **pendant l'analyse** : l'écran de validation s'ouvre sur un brouillon complet. Sans clé valide, la ligne arrive à zéro, à compléter.

En **analyse approfondie** ([ia.md](ia.md#analyse-approfondie)), le modèle interroge lui-même le catalogue et choisit la fiche : l'étape 3 disparaît. Il reçoit jusqu'à six fiches par libellé (référence, nom **long**, rayon, six teneurs, `null` compris). Une fiche choisie donne une ligne automatique, à la confiance que le modèle a dite ; une référence inventée repart vers l'étape 4.

### Conversion des quantités

```
G      → le poids rendu par le modèle (grams) fait foi
OZ     → 28,349523125 g          FL OZ → 29,5735295625 ml × densité
ML     → × densité (1,00 aujourd'hui : aucune source ne la publie)
PIECE  → portion de la fiche, sinon poids estimé par le modèle, sinon 100 g
SLICE  → portion de la fiche, sinon 30 g
TBSP   → 15 g        TSP → 5 g       BOWL → 250 g       GLASS → 200 g
PLATE  → 350 g (toujours : une assiette n'est pas une propriété de l'aliment)
```

**La portion nommée de la fiche l'emporte toujours sur le forfait** (« 1 bol » de céréales : 40 g, pas 250). Le poids estimé par le modèle passe avant un forfait, jamais avant une mesure. Toute conversion appuyée sur un défaut est signalée à l'écran : l'utilisateur voit quand l'application devine.

L'once et l'once liquide sont des **unités de saisie** : la ligne garde ce qui a été tapé. La livre n'est qu'un affichage.

## Licences et obligations

- **CIQUAL — Etalab 2.0** : citer l'ANSES et la version. L'écran « À propos » l'affiche.
- **Open Food Facts — ODbL 1.0** : attribution dans « À propos » ; aucune base dérivée n'est redistribuée (le cache est local, produit à l'usage). Le fichier d'export, fait par l'utilisateur pour lui-même, porte quand même la mention des sources dans son en-tête.
- **Ne jamais versionner** un extrait massif d'Open Food Facts.
