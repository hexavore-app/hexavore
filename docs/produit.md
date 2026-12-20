# Produit

## L'intention

Quelqu'un qui suit son alimentation abandonne presque toujours pour la même raison : **noter coûte trop cher**. Chaque choix se juge à une question : *est-ce que ça rapproche ou éloigne du « manger noté en cinq secondes » ?*

D'où, partout dans l'application :

- le chemin le plus court part de l'accueil, sans navigation ;
- les récents et les favoris passent avant la recherche ;
- **l'IA propose, elle ne décide pas** : un écran de validation, éditable et déjà rempli, précède tout enregistrement — valider coûte un tap ;
- une donnée absente ne bloque jamais : un produit sans fibres s'enregistre, avec le trou visible.

**Pour qui.** Un adulte en bonne santé qui suit son alimentation pour lui-même : perte de poids, prise de masse, curiosité, sport. Ce n'est **pas** un outil médical — pas de pathologie, pas de prescription. Un avertissement le dit à l'onboarding et dans les réglages.

## Ce que fait l'application

- **Objectif** : âge, sexe, taille, poids, métier, séances de sport, poids visé et échéance → six objectifs quotidiens (calories, protéines, glucides, sucres, lipides, fibres), modifiables à la main. Les formules sont dans [nutrition.md](nutrition.md).
- **Quatre façons de noter** : code-barres, photo analysée par une IA, recherche dans le catalogue, phrase écrite. Plus les récents, les plats favoris et l'aliment personnel créé de toutes pièces.
- **Tout reste corrigeable** : chaque ligne de chaque jour, passé compris.
- **Le jour** : l'hexagone des six compteurs, les plats, ce qu'il reste.
- **L'historique** : un calendrier où chaque jour se colore selon l'atteinte des objectifs.
- **Le poids** : journal, courbe de tendance, et une proposition d'ajustement de l'objectif que l'utilisateur accepte ou non.
- **La progression** : séries de jours notés et de jours dans l'objectif, paliers, niveau. Locale, dérivée du journal, comparée à personne. Seuls les 3 premiers plats du jour rapportent des points. Un joker par tranche de 7 jours de série (2 au plus) gèle tout seul un jour vide : les deux séries tiennent sans monter (le jour n'est pas parfait), et l'accueil l'annonce à l'ouverture suivante. **Ce qui pousse** : un arbre-cabane ou une flèche de cristal, au choix dans *Apparence*, au centre de l'anneau de niveau et en tête de la progression. Le choix est proposé une fois, par un message d'ouverture (refermer garde l'arbre). Huit étapes, tirées du niveau (1, 2, 4, 6, 9, 13, 18, 25) : il ne recule jamais. Une série cassée le fait faner ; on reprend, il se remet en trois jours. Les dessins sortent de `tooling/ce-qui-pousse/dessins.py`. Un palier pris ne verse pas ses points tout seul : l'accueil le signale d'une pastille sur l'anneau, jamais d'une notification, et on le **récupère** dans la progression, sans limite de temps. Un niveau qui monte se fête (2 s, une vibration si le système le permet, un toucher pour passer), sur l'accueil quand un plat le fait passer, dans la progression quand une récompense récupérée le fait ; un niveau qui change l'étape montre le nouveau dessin. La progression montre le niveau autour de ce qui pousse, les deux séries (la semaine en pastilles, le jour gelé d'un flocon), les jokers en jetons, les récompenses à récupérer, le prochain palier de chaque famille avec sa barre, et la vitrine des médailles. Les paliers pris avant la 2.1.0 comptent comme récupérés. Le niveau se compare aux points rangés, qui ne descendent pas : supprimer puis remettre un plat ne refait pas la fête.
- **Les rappels**, qui se taisent quand ils n'ont rien à dire : trois repas, la série, la pesée, le retour après une absence, l'étape atteinte (avec son dessin, déplié), le dessin qui fane et l'ajustement d'objectif, dans quatre canaux Android (Série, Repas, Poids, Progrès ; le retour va dans Repas, l'ajustement dans Poids). Tous les rappels hors repas et série sont éteints tant qu'on ne les allume pas, installation neuve comme mise à jour. Trois par jour au plus, jamais deux à moins de trois heures, rien entre 22 h et 8 h (sauf une heure réglée à la main) ; un rappel qui en gênerait un prioritaire dans les trois heures s'efface (série, puis repas : un soir vide, le dîner laisse la place à la série). L'heure d'un repas est apprise après une semaine : 45 minutes après l'heure où on le note d'habitude, le jour même, entre 8 h et 21 h 45 ; une heure réglée à la main ne bouge plus. Un rappel ignoré (pas touché, et son repas pas noté dans les deux heures) trois fois de suite ne sonne plus qu'un jour sur deux ; au septième, il annonce une fois sa pause et se tait jusqu'à ce que ce repas soit noté. La pesée sonne à 8 h 15, une semaine après la dernière, seulement si on a déjà pesé ; ignorée, elle ne revient qu'après une nouvelle pesée. Le retour sonne au troisième jour sans repas noté, puis au septième, puis se tait. L'étape atteinte sonne le matin, une fois par étape ; à la première ouverture après la mise à jour, l'étape où l'on se trouve est posée sans annonce. Le dessin qui fane sonne le soir, une fois par cassure, si rien n'est noté ce jour-là. L'ajustement d'objectif sonne une fois par suggestion prête. Ce qui pousse y parle, à la première personne, même voix pour l'arbre et le cristal : plusieurs phrases par rappel, jamais deux fois de suite la même ; elles peuvent citer la série, les calories qui restent (jamais un dépassement) ou le plat d'hier au même moment, jamais le poids ni le joker. Boutons : « Noter » (l'accueil, barre de saisie prête ; sans clé d'IA, le menu « + »), « Photo » avec une clé d'IA (l'appareil photo), « Comme hier » s'il y a un plat d'hier à ce moment (la validation préremplie, jamais un enregistrement direct). Sur l'écran verrouillé, seulement le titre public : « Déjeuner à noter », « Ta série t'attend », « Pesée à faire », « Un repas à noter », « Ce qui pousse » ou « Un ajustement à voir ».
- **La girouette** : après une mise à jour, l'accueil montre ce qu'elle apporte, une page par nouveauté (`Novelty`), avant tout autre message et une seule fois ; on la passe dès la première page, et on la revoit dans *À propos*. Sa première page, quand elle porte ce qui pousse, est le choix entre l'arbre et le cristal : elle tient lieu du message de choix pour ceux qui mettent à jour. Une installation neuve ne la voit pas, une version de corrections se tait. La version dont les nouveautés ont été dites est rangée avec le registre des ouvertures ; un registre sans version mais avec des ouvertures vient de la 1.2.0.
- **La sauvegarde** : export et import d'un fichier (voir [donnees.md](donnees.md)).
- **Deux langues**, français et anglais, interface et noms d'aliments.

## Contraintes fermes

Elles conditionnent l'architecture et ne se négocient pas en route.

1. **Aucun serveur.** Les seuls appels sortants vont vers Open Food Facts et vers le fournisseur d'IA choisi par l'utilisateur, avec **sa** clé.
2. **Hors-ligne d'abord.** Recherche, saisie, consultation, objectifs : tout marche en mode avion. Seuls le scan d'un produit inconnu et l'IA demandent du réseau.
3. **La clé d'API ne quitte jamais l'appareil** : ni export, ni sauvegarde système, ni journal.
4. **Aucune photo ne quitte l'appareil sans un geste.** Celle envoyée à un modèle est supprimée dès la réponse ; celle qui accompagne un plat validé reste sur le téléphone, s'efface d'un geste, et un réglage permet de n'en garder aucune.
5. **Zéro collecte.** Pas d'analytics, pas de rapport de plantage automatique, pas d'identifiant publicitaire. L'application sait préparer un courriel de rapport (plantage, proposition d'IA fausse ou choquante) ; c'est l'utilisateur qui l'envoie, ou non.

La politique de confidentialité ([`confidentialite/`](../confidentialite/)) décrit ces flux. **Elle change dans la même pull request que le flux qu'elle décrit** ; le workflow `politique.yml` republie alors le site.

## Hors périmètre, et pourquoi

| Fonctionnalité | Pourquoi pas |
|---|---|
| Micronutriments | Trente compteurs rendraient l'écran illisible. Le catalogue garde déjà les acides gras saturés et le sel. |
| Sucres ajoutés | La donnée n'existe quasiment pas, ni dans Open Food Facts ni dans CIQUAL. |
| Suivi de l'exercice, podomètre | Le métier et les séances couvrent le besoin ; Health Connect serait une fonctionnalité à part entière. |
| Social, classements, défis | Suppose des autres, donc un serveur. |
| Fusion de sauvegardes multi-appareils | La restauration remplace ; fusionner demande une vraie résolution de conflits. |
| iOS, Wear OS | Hors moyens. Le widget Android est le premier candidat. |

**Écrit mais tenu en réserve** : la contribution de fiches à Open Food Facts (sous le compte de l'utilisateur), et quatre des six fournisseurs d'IA. Le code existe et il est testé ; il manque un essai réel avant de le proposer. Chacun revient en changeant un drapeau.

**À venir** : la sauvegarde Google Drive (le port `BackupTarget` l'attend), le paysage (non bloqué, mais pas optimisé), un profil de référence (*baseline profile*) pour la première ouverture de l'écran de validation, AGP 9 (il attend detekt 2.0 stable).

## Cibles

- Ajouter un aliment déjà connu depuis l'accueil : **≤ 3 taps, ≤ 5 s**.
- Scan d'un produit connu d'Open Food Facts : **≤ 2 s** en 4G, instantané s'il a déjà été scanné.
- Recherche : résultats **≤ 150 ms** après l'anti-rebond, hors-ligne, dès le 2ᵉ caractère.
- Photo → proposition éditable : **≤ 10 s**.
- Aucune saisie perdue à une rotation, un passage en arrière-plan ou la mort du processus.
- Tout est utilisable avec TalkBack.

## Plateforme

- **minSdk 26** (Android 8.0) : `java.time`, Keystore et notifications sans couche de compatibilité.
- **targetSdk 36** : le Play Store l'exige.
- **Portrait** d'abord.
- **L'anglais est le repli** : il occupe `values/`, le français vit dans `values-fr/`. Un appareil réglé en allemand reçoit donc de l'anglais. La langue suit le système et se force dans *Apparence*.
