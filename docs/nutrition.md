# Calculs nutritionnels

Toutes les formules, avec leurs sources et leurs limites. Elles vivent dans `:domain`, en Kotlin pur, et `GoalCalculatorTest` rejoue l'exemple complet plus bas.

## Les mesures acceptées

Les bornes écartent une faute de frappe, pas un corps rare. Elles vivent dans `BodyBounds`, lues par l'onboarding, le profil et le journal de poids.

| Mesure | Plage | Pourquoi |
|---|---|---|
| Âge | 18 à 100 ans | Dépense, planchers et seuils d'IMC sont ceux d'un adulte ; la politique de confidentialité dit aussi 18 ans. |
| Taille | 100 à 250 cm | Hors de là, une taille tapée en mètres. |
| Poids | 25 à 350 kg | Ce que pèse un adulte. |
| IMC | 12 à 80 | Deux mesures plausibles peuvent faire un couple qui ne l'est pas. |

Le poids se juge sur la taille, et l'écran annonce la plage en kilos entiers arrondis vers l'intérieur (« pour 175 cm, entre 37 et 245 kg ») : ce qu'il annonce est exactement ce que la règle accepte.

## Dépense

**Métabolisme de base : Mifflin-St Jeor**, recommandée par l'Academy of Nutrition and Dietetics. Plus juste que Harris-Benedict sur les populations actuelles, et sans le taux de masse grasse que demande Katch-McArdle.

```
Homme :        BMR = 10 × poids(kg) + 6,25 × taille(cm) − 5 × âge + 5
Femme :        BMR = 10 × poids(kg) + 6,25 × taille(cm) − 5 × âge − 161
Non précisé :  terme constant à −78, la moyenne des deux
```

Le poids est le poids actuel (dernière pesée). Marge d'erreur ±10 % : c'est l'ajustement hebdomadaire qui corrige.

**Dépense totale** : `TDEE = BMR × facteur`, où le facteur se compose de deux réponses, le métier et les séances.

```
facteur = socle du métier + 0,05 × séances hebdomadaires (0 à 5), plafonné à 1,90
```

| Métier | Socle |
|---|---|
| `DESK` — assis la majeure partie du temps | 1,20 |
| `AT_HOME` — pas de métier à décrire : retraite, foyer, entre deux emplois | 1,30 |
| `ON_FEET` — debout, sans charge | 1,40 |
| `PHYSICAL` — effort physique soutenu | 1,60 |

Un maçon sans sport dépense plus qu'un cadre qui court trois fois par semaine : le travail est un socle, il ne se devine pas d'un nombre de séances. Les socles sont calés pour que « debout, trois séances » donne 1,55. `AT_HOME` se place entre les deux premiers : on bouge plus qu'assis à un bureau, sans les heures debout d'un métier. Au-delà de 1,90, Mifflin-St Jeor sort de son domaine de validité.

L'exercice est intégré au facteur, pas noté au jour le jour : les montres surévaluent la dépense de 20 à 90 %, et qui « mange ses calories brûlées » dérive.

## Objectif calorique

```
Δpoids     = poids_visé − poids_actuel             (kg, signé)
Δkcal/jour = (Δpoids × 7 700) / jours jusqu'à l'échéance
objectif   = TDEE + Δkcal/jour
```

7 700 kcal par kilo de tissu adipeux : une approximation linéaire, d'où l'ajustement hebdomadaire.

### Garde-fous

Dans cet ordre ; chacun peut réduire l'ambition, jamais l'augmenter.

1. **Vitesse** : perte ≤ 1 % du poids par semaine, prise ≤ 0,5 %.
2. **Écart** : |Δkcal| ≤ 25 % du TDEE.
3. **Plancher** : 1 200 kcal (femme), 1 500 (homme), 1 350 (non précisé). Il retient un déficit, **il ne crée jamais de surplus** : si la dépense est déjà sous le plancher, aucun déficit n'est proposé, l'objectif reste la dépense, et l'écran conseille un avis professionnel.
4. **Plafond de prise** : +20 % du TDEE.

Quand un garde-fou mord, l'application **ne refuse pas** : elle propose la date atteignable à un rythme sûr, ou de garder la date avec un objectif tronqué, signalé. Interdire pousse à mentir sur son poids.

### Le poids visé

Les garde-fous bornent un rythme ; le poids visé, lui, se refuse quand il ne tient pas :

- il suit le sens de la stratégie (plus bas pour perdre, plus haut pour prendre) ;
- une perte s'arrête à un IMC de 18,5, au kilo supérieur ;
- une prise s'arrête à la borne haute de la plage de poids.

## Répartition des macros

Dans cet ordre : protéines (le besoin le plus contraint), lipides (un plancher physiologique), fibres, puis glucides en solde.

| Macro | Règle |
|---|---|
| **Protéines** | Par kg de **poids visé** : 1,8 g en déficit, 1,6 au maintien, 2,0 en prise. Bornes 0,8 à 2,5 g/kg. |
| **Lipides** | 25 % des calories en déficit, 30 % sinon. Plancher 0,6 g/kg de poids actuel, qui prime. |
| **Fibres** | 14 g pour 1 000 kcal, entre 25 et 50 g. |
| **Glucides** | Le solde : `(kcal − 4 P − 9 L − 2 F) / 4`. |
| **Sucres** | Plafond OMS : ≤ 10 % des calories, appliqué aux sucres totaux faute de donnée sur les sucres libres. |

Les fibres passent **avant** les glucides parce qu'elles comptent 2 kcal/g (règlement UE 1169/2011) et sont séparées des glucides dans CIQUAL comme dans Open Food Facts : les calculer après le solde distribuerait deux fois les mêmes calories.

Si les glucides tombent sous **100 g**, les lipides descendent jusqu'à leur plancher, puis les protéines jusqu'à 1,4 g/kg. Les fibres ne bougent jamais. Si c'est encore insuffisant, l'objectif calorique est trop bas, et l'écran le dit.

**Atwater** partout : protéines 4, glucides 4, lipides 9, fibres 2 kcal/g. L'alcool n'est pas modélisé : une boisson se note par sa fiche, dont les calories sont justes. **Les calories font foi** ; `4P + 9L + 2F + 4G` retombe sur l'objectif à quelques kcal près, et l'écart n'est ni affiché ni corrigé.

### Objectifs et limites

La nature appartient à la macro, dans le domaine, et non à chaque écran.

| Objectif (à atteindre) | Limite (à ne pas dépasser) |
|---|---|
| Calories, protéines, fibres | Glucides, sucres, lipides |

Le plancher des lipides est tenu au calcul de l'objectif, une fois pour toutes : au jour le jour, ils sont un budget. Le rendu de cette distinction est dans [interface.md](interface.md).

## Exemple complet

Homme, 35 ans, 182 cm, 88 kg, debout avec trois séances (facteur 1,55), vise 80 kg en 182 jours.

```
BMR   = 10×88 + 6,25×182 − 5×35 + 5            = 1 847,5 kcal
TDEE  = 1 847,5 × 1,55                         = 2 863,6 kcal
Δkcal = (−8 × 7 700) / 182                     = −338,5 kcal/jour
Garde-fous : 0,35 %/sem < 1 % ; 11,8 % < 25 % ; 2 525 > 1 500     ✓
Objectif                                       = 2 525 kcal

Protéines = 1,8 × 80              = 144 g  →   576 kcal
Lipides   = 25 % × 2 525 / 9      =  70 g  →   630 kcal   (plancher 52,8 g ✓)
Fibres    = 14 × 2,525            =  35 g  →    70 kcal
Glucides  = (2525−576−630−70) / 4 = 312 g  → 1 248 kcal
Sucres    ≤ 10 % × 2 525 / 4      =  63 g  (plafond)
Contrôle  : 2 524 kcal, 1 kcal d'arrondi
```

## Ajustement hebdomadaire

Ce qui garde un objectif juste au bout de trois mois. **Il ne modifie jamais rien tout seul.**

**Le signal.** Le poids brut varie de ±2 kg d'un jour à l'autre. On compare deux moyennes sur 7 jours espacées d'une semaine, avec au moins **3 pesées** dans chaque fenêtre ; sinon, rien n'est proposé. La pente visée est celle que l'objectif a annoncée à son début : la recalculer depuis aujourd'hui durcirait la cible à chaque jour manqué.

La courbe de l'écran de poids, elle, n'attend pas trois pesées : elle trace une tendance présente dès la première pesée, qui oublie à proportion du temps écoulé.

**Les conditions**, toutes réunies :

1. au moins **14 jours** depuis le dernier ajustement accepté ;
2. au moins **10 des 14** derniers jours portent une saisie : un journal troué ne dit pas si l'écart vient du métabolisme ou de la saisie ;
3. |pente réelle − pente visée| > **0,15 kg/semaine** sur **deux** semaines consécutives.

**La correction** : `(pente visée − pente réelle) × 7 700 / 7`, bornée à **±150 kcal**. Le nouvel objectif repasse par les garde-fous, qui peuvent l'annuler mais **jamais l'inverser** : une correction de sens contraire à l'écart ne se propose pas.

**La carte** paraît sur l'écran de poids et en tête de l'accueil quand il montre aujourd'hui. Trois issues : *Accepter* (un nouvel objectif), *Ignorer* (reproposé dans deux semaines), *Ne plus proposer*. Aucune notification.

## Versionnement des objectifs

Un objectif n'est **jamais modifié** : tout changement (recalcul, saisie à la main, ajustement) crée une ligne, et l'ancienne reçoit une date de fin. Une journée passée se juge donc toujours avec l'objectif qui était le sien.

Un objectif est **calculé** ou **saisi** (`origin`), et c'est l'objectif entier qui l'est : un recalcul ne réécrit pas des chiffres posés à la main sans qu'on le demande.

## Ce qui n'est pas modélisé

Thermogenèse adaptative, effet thermique des aliments (déjà dans les facteurs), cycle menstruel (le lissage sur 7 jours l'atténue, et la modéliser demanderait des données intimes), composition corporelle (sans mesure fiable, ce serait une fausse précision). L'ajustement hebdomadaire absorbe l'essentiel empiriquement.
