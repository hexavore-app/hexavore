# Interface

Le détail de chaque composant est dans son KDoc, dans `:core:designsystem`. Cette page porte les règles qui valent pour tous.

## Le parti pris

Néon sur noir profond, mais un néon **fonctionnel** : la lumière hiérarchise, elle ne décore pas.

1. **Une seule chose brille à la fois par zone.**
2. **Le fond reste sombre et neutre** : la couleur vit dans les traits, les anneaux et les lueurs, jamais en aplat large.
3. **Une couleur porte un sens et un seul** : chaque macro a sa teinte, partout.

## Couleurs

| Macro | Teinte | Hex |
|---|---|---|
| Calories | cyan | `#00E5FF` |
| Protéines | magenta | `#FF2D95` |
| Glucides | violet | `#9D4EDD` |
| Sucres | violet clair, dérivé des glucides dont ils sont une partie | `#D9A5FF` |
| Lipides | ambre, seule teinte chaude | `#FFB020` |
| Fibres | vert | `#39FF88` |

Fond `#08080C` : le noir pur fait des bords durs autour des lueurs et bave au défilement sur OLED. Les déclinaisons (`glow`, `muted`) se dérivent par programme, jamais à la main. Les six teintes dépassent 7:1 sur le fond : elles portent du texte. **Jamais de texte foncé sur un aplat néon.**

**La couleur ne porte jamais seule une information** (daltonisme : magenta et violet, cyan et vert se confondent). Chaque jauge porte un libellé ou une initiale. Là où rien ne tient, c'est la **position** : un seul ordre partout, celui de l'hexagone — **calories, protéines, fibres, glucides, sucres, lipides, dans le sens horaire depuis le haut**. Hexagone, pastilles du calendrier et barres le suivent, et il se déduit de la figure au lieu d'être recopié.

**Une proposition de l'IA se distingue par la forme, jamais par une septième couleur** : contour en pointillés (mesuré en dp) et un glyphe. Les autres sources ont un contour plein et neutre. L'or est réservé à ce qui célèbre (journée parfaite, palier) et ne se compare jamais aux six.

**Le thème clair** est fourni, mais secondaire : fonds inversés, macros assombries de 25 %, aucune lueur. **Lacune connue** : le cyan assombri (`#00ABBF`) tient 2,8:1 sur blanc, sous le AA, et il porte du texte (boutons, indicateurs). La corriger demande des teintes de texte propres au thème clair : c'est une décision de palette, pas un correctif d'écran. Un voile posé sur une image (l'aperçu du scan) est **sombre dans les deux thèmes**, et c'est une `Surface` (`ScrimSurface`), pour que l'encre suive le fond.

## Objectifs et limites

La distinction de [nutrition.md](nutrition.md#objectifs-et-limites) se lit sur les **barres**, qui portent la valeur : une barre pleine vaut l'objectif, une limite dépassée le montre. Dans l'hexagone, les six quartiers se traitent pareil, sinon une figure où trois quartiers s'allument et trois non se lirait comme un défaut. Le contour de l'objectif est tracé par-dessus et n'est jamais masqué. Un dépassement fait rétrécir l'hexagone cible, et à 150 % le quartier s'arrête en dents de scie.

Une journée tenue de bout en bout vaut **une** couleur dans le calendrier, et c'est la seule.

## Typographie, espace, mouvement

- **Inter**, embarquée, seule police. **Chiffres tabulaires** sur tout compteur, pour qu'un total qui passe de 1 199 à 1 200 ne fasse pas sauter la mise en page.
- Grille de 4 dp, marge d'écran 16 dp. Cible tactile **48 × 48 dp** minimum, même quand le visuel est plus petit.
- Durées et courbes dans `Motion` : jauge 400 ms, feuille 300 ms, appui 100 ms, rebond de ce qui pousse 640 ms, halo d'un nouveau plat 900 ms, éclat de l'anneau de niveau 600 ms, célébration 2 s, lueur d'un quartier 700 ms, trait d'or 1,4 s, repli d'un plat 300 ms, éclair d'un code lu 450 ms, quartier de l'attente 180 ms, ligne de l'IA 360 ms (140 ms entre deux), reprise de ce qui pousse 1,2 s, objectifs qui comptent 900 ms, photo qui s'ouvre 320 ms, étincelles d'une récompense 450 ms puis jauge 900 ms, respiration d'une récompense qui attend 1,6 s. Toucher l'arbre le fait **ressort** (il s'écrase, s'étire, se pose), toucher le cristal le fait **frissonner** sur sa base avec une étincelle à la pointe ; sans animation, le dessin n'est plus touchable. Quand un **nouveau** plat vient d'être noté (pas une modification), l'accueil le fête d'un **halo** : l'hexagone bat une fois, un anneau aux couleurs des calories s'élargit en s'effaçant, « +420 kcal » monte ; il part une fois l'accueil revenu au premier plan, après avoir ramené la page en haut, où elle reste. La ligne du plat s'illumine ensuite une fois, quand elle paraît (tout de suite, ou quand on y descend). Si le plat rapporte des points, l'**anneau de niveau** avance en même temps, des étincelles partant de sa pointe ; quand un niveau passe, il se remplit, éclate, et la **célébration** ne vient qu'après : jamais pendant le fondu de retour, le halo ou l'anneau. Sa gerbe part de l'anneau. Le premier plat du jour fait monter la série : son nombre passe en pastille sous l'anneau, le temps qu'il avance. Après le halo, une **cible** (calories, protéines, fibres) qui entre dans sa fourchette fait luire son quartier, et une journée qui devient parfaite fait passer un **trait d'or** sur le contour de l'hexagone ; une fois par journée, jamais pour une limite. Le restant **défile** chiffre par chiffre. À chaque lancement de l'app, au premier affichage de la journée, l'hexagone part de zéro et le restant défile depuis zéro, comme à la fin de l'onboarding ; la rotation et le retour sur l'écran ne le rejouent pas. La ligne « mangé sur total » compte avec lui ; les barres n'y participent pas. Un plat supprimé se **replie**, et « Annuler » le fait revenir à sa place. Les jours qu'un joker a sauvés gardent un **flocon** dans le calendrier ; le givre s'y pose en animation, une fois, quand le joker est annoncé. Au scan, la ligne de visée balaie la zone ; au code lu, un éclair cyan et une coche, le temps de quitter l'écran. Pendant que l'IA analyse, les six quartiers d'un petit hexagone grandissent et se resserrent tour à tour, sans changer d'opacité ; c'est cet hexagone qui attend dans la saisie rapide et la reprise. Les lignes qu'elle propose **sortent de la photo** (ou de la phrase) une à une, et le total compte avec elles ; une fois par proposition. Au premier plat après une série cassée, ce qui pousse, fané et affaissé, se redresse et reprend ses couleurs avec l'anneau. À la fin de l'accueil, l'hexagone des objectifs se dessine et les six valeurs comptent. Une photo s'ouvre depuis sa vignette et y retourne. Sur la courbe de poids, un appui désigne la pesée la plus proche (ligne verticale, bulle avec date, poids et tendance, qui passe de l'autre côté près du bord) ; un appui long puis glisser la fait suivre au doigt, avec une vibration légère à chaque pesée accrochée. Au lecteur d'écran, chaque pesée de la courbe est un élément, lu dans l'ordre des dates avec la phrase de la liste. Dans la progression, « Récupérer » fait filer des étincelles du bouton à l'anneau (la page remonte d'abord s'il est hors de vue), qui monte et éclate si un niveau passe ; la célébration vient ensuite, sa gerbe partant de l'anneau. **Vibrations légères** (`Haptics`, coupées par le réglage du système) : valider un plat, lire un code, récupérer une récompense, accrocher une pesée sur la courbe, cocher une case ou un interrupteur. **Une animation ne boucle que si elle dit un état qui dure** : une attente (le scan qui cherche un code, l'IA qui analyse) ou une chose qui attend un geste (une récompense à récupérer respire, 1,6 s). Jamais pour décorer. Quand le système demande zéro animation, elles tombent à zéro. Les délais qui ne sont pas des animations (annulation d'une suppression, lecture d'une célébration) vivent dans `Timing` et ne tombent pas à zéro.

## Accessibilité

- Contraste AA partout, AAA sur les compteurs principaux.
- Une jauge annonce une phrase utile (« Protéines, 87 grammes sur 144 »), pas « barre de progression ».
- Une ligne du journal est **un** nœud, avec ses actions (modifier, supprimer). L'hexagone, lui, propose six actions (une par macro) mais n'annonce aucune valeur : ce sont les barres, juste en dessous, qui les disent. Si les barres disparaissent, l'hexagone doit reprendre l'annonce.
- La mise en page tient à 200 % de police (`sp` partout, aucune hauteur fixe sur un conteneur de texte).
- Une action destructrice ne s'atteint jamais par le seul balayage : le balayage change de jour.

## Ressources

Seul `:core:designsystem` définit une couleur (`MacroColors.kt`, `NeonTheme.kt`) ou une durée (`Motion.kt`). Hors de ce module, la règle detekt `HardcodedColor` le refuse. Les dimensions et les durées en dur ne sont tenues que par la relecture : une règle sur les `.dp` faisait autant de faux positifs que de vrais.

`values/colors.xml` ne porte que les fonds (et la teinte des notifications), parce que le fond de l'icône de lancement et celui de la fenêtre se lisent avant Compose ; les six teintes des compteurs n'existent qu'en Kotlin. L'icône de lancement, une fourchette dans une jauge en anneau, est écrite par `tooling/icone/dessiner.py`, qui lit ses teintes dans `MacroColors.kt` ; `LauncherIconTest` vérifie qu'elle tient dans le disque visible sous tous les masques, que ses arcs portent les teintes des compteurs et que la variante thématique reprend les mêmes tracés.

Les barres système se règlent **dans le thème de fenêtre**, jamais dans le code : Android 15 a rendu obsolètes les appels qui les colorent, et le Play Store les signale. La règle `DeprecatedSystemBars` le vérifie.
