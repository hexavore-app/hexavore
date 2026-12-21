# Données, sauvegarde et confidentialité

## Où elles vivent

| Donnée | Emplacement | Dans l'export ? |
|---|---|---|
| Journal, catalogue local, profil, objectifs, poids, favoris, progression | `hexavore.db` (Room) | oui |
| Photos des plats | `filesDir/plats/<id du plat>.jpg` | oui |
| Clés d'API | préférences chiffrées par le Keystore | **jamais** |
| Réglages d'affichage, rythme des messages à l'ouverture, rappels qui ont sonné (les 10 derniers de chacun, et s'ils ont été touchés) | préférences | non |
| Photo en route vers un modèle | `cacheDir`, supprimée à la réponse | sans objet |
| Table CIQUAL | `ciqual.db`, dans l'APK, lecture seule | non |

**La sauvegarde d'Android** est ouverte, par liste blanche (`data_extraction_rules.xml`, et `backup_rules.xml` pour Android 11 et avant), pour qu'un nouveau téléphone retrouve le journal sans export :

- `hexavore.db` et les préférences, **sauf `ai_settings.xml`** : les clés sont chiffrées par le Keystore, qui ne suit pas l'appareil ; elles seraient illisibles de l'autre côté ;
- vers le nuage, seulement chiffré de bout en bout (`disableIfNoEncryptionCapabilities`, `clientSideEncryption`), et **sans les photos** : le quota de 25 Mo, dépassé, fait échouer toute la sauvegarde ;
- d'appareil à appareil, avec les photos, sans quota ;
- jamais la table CIQUAL (dans l'APK), la copie de sécurité d'avant restauration, le brouillon de photo, ni la base de WorkManager (les rappels sont replanifiés au lancement).

`BackupRulesTest` tient ces règles. C'est Android qui envoie, par son service de sauvegarde, pas l'application : à notre lecture, rien de plus à déclarer dans « Sécurité des données », mais l'aide de Google ne le dit pas en toutes lettres. La politique le décrit. L'onboarding propose aussi, dès la première étape, « J'ai déjà une sauvegarde », qui restaure un export et mène droit à l'accueil.

## Conventions

- Identifiants : UUID en `TEXT`, générés par l'application (`IdGenerator`).
- Dates : `TEXT` ISO-8601. Instants : `INTEGER`, millisecondes UTC.
- Masses en **grammes** et **kilogrammes**. L'impérial est une saisie ou un affichage, jamais un stockage.
- **`NULL` veut dire inconnu, jamais zéro.** C'est l'erreur la plus facile à introduire et la plus difficile à voir. Elle est testée.

## Invariants

**Une ligne de journal fige ses valeurs.** `food_entry` copie les six valeurs à l'enregistrement. Un journal est un registre d'événements : une fiche reformulée, corrigée ou supprimée ne repeint pas l'historique. `food_id` n'est qu'un lien de provenance.

**Un objectif n'est jamais modifié, il est remplacé** ([nutrition.md](nutrition.md#versionnement-des-objectifs)). Il y a au plus un objectif ouvert, tenu par un index unique. La validation de schéma de Room ne voit pas un index perdu : c'est le test de migration qui le vérifie.

**Un plat, pas un repas nommé.** On n'entre jamais une ligne seule : elle appartient à un plat, qui porte la date, l'heure, le moment de la journée (facultatif), un titre (facultatif) et la source (`MANUAL`, `BARCODE`, `PHOTO_AI`, `TEXT_AI`, `FAVORITE`). **La source n'est jamais réécrite** : corriger une proposition de l'IA n'en fait pas une saisie à la main. Un plat dont on retire toutes les lignes est supprimé.

**Une journée sans saisie n'a aucune ligne.** On distingue ainsi « rien de noté » et « journée à zéro ».

**Un favori référence des aliments vivants** : rejouer « mes flocons du matin » relit la fiche courante, et le plat produit fige ensuite ses valeurs. Le favori enregistre aussi les six valeurs, pour qu'une ligne tapée à la main ou une fiche supprimée puisse encore être rejouée. Le nom d'un favori est unique une fois normalisé. Un plat rejoué garde le lien vers son favori jusqu'à ce qu'on modifie une de ses lignes.

**La progression ne range que ce qui ne se dérive pas.** Points, meilleure série et meilleure série parfaite sont des **planchers** : ils ne redescendent jamais, sinon supprimer un plat ferait perdre un niveau. Seule exception, l'import : les points repartent du journal lu, et le plancher du fichier n'est pas repris, car il pouvait venir d'un autre historique et figer les points. Les paliers débloqués gardent leur date, et s'ils sont récupérés (`claimed`) : un palier pris attend qu'on récupère ses points, qui ne comptent qu'ensuite. La migration 9 → 10 marque récupérés ceux d'avant, pour que personne ne perde de points. La sauvegarde porte la liste des paliers à récupérer (`unclaimed`, vide par défaut). Tout le reste (série en cours et ses jokers, nombre de plats, modes essayés) se recalcule depuis le journal : rattraper un jour gelé rend son joker. Seul le dernier jour gelé annoncé est rangé, avec le registre des ouvertures. Une ligne absente vaut zéro.

**La photo n'a pas de colonne** : le nom du fichier est l'identifiant du plat, donc rien ne peut se désaccorder. Supprimer un plat n'efface pas sa photo, puisque la suppression s'annule. C'est le **balayage du démarrage** qui retire les photos orphelines.

**Une fiche CIQUAL est copiée dans `food` au premier usage**, pas à l'installation. Ses portions, ses teneurs complétées, son rayon et son titre court restent dans `ciqual.db`, relus par code.

## Migrations

- Explicites, **jamais** `fallbackToDestructiveMigration` : perdre un journal est irrattrapable.
- Schémas exportés dans `core/database/schemas/` et versionnés.
- Chaque migration est testée sur des données (`MigrationTest`), et un test fait tourner toute la chaîne `1 → N` sur une base peuplée.
- On préfère une colonne nullable à une table nouvelle, et une table nouvelle à un renommage : c'est le renommage qui casse les sauvegardes. C'est pourquoi `activity_level` garde son nom alors qu'il porte désormais le métier.

## Export et import

Les deux se font depuis l'écran Sauvegarde, par le Storage Access Framework : un document par geste, écrit et lu en flux. L'archive ne passe jamais en mémoire, car un an de photos pèse des centaines de mégaoctets.

```
hexavore-AAAA-MM-JJ.zip
├── hexavore.json.gz     le journal, en premier
└── photos/<id du plat>.jpg
```

Le journal est un JSON lisible et réparable à la main (`formatVersion`, `appVersion`, `exportedAt`, l'attribution des sources, puis profil, objectifs, pesées, plats, lignes, aliments, favoris, état de l'ajustement). Il ne porte que ce que la base tient, au moyen des mêmes mappeurs. `foods` contient tout le catalogue local, fiches CIQUAL comprises, pour qu'une restauration hors-ligne ne montre pas des lignes anonymes.

**Ce qui n'y est pas** : les clés, les réglages de l'appareil (thème, langue, ce qui pousse), les photos orphelines.

**Versions.** `formatVersion` augmente à chaque changement incompatible, et l'import applique une chaîne de migrations, comme Room. Un fichier **plus récent** que l'application est refusé entier, jamais importé à moitié. C'est pour cela que le journal vient en premier dans l'archive. Un champ facultatif ajouté ne change pas la version. Un ancien `.json.gz` sans photos se relit tel quel.

**Restaurer remplace, ne fusionne pas.** Une copie de sécurité du journal est faite juste avant, et l'écran Sauvegarde permet de revenir en arrière. Elle ne double pas les photos, qui restent sur le disque jusqu'au balayage suivant. Tous les enregistrements portent `id`, `created_at` et `updated_at` : une fusion par dernier écrivain reste possible un jour.

**Google Drive** n'existe pas encore. Le port `BackupTarget` l'attend ; la copie de sécurité interne en est déjà une implémentation. Le jour venu : `appDataFolder` et le scope `drive.appdata` seul (non sensible, donc sans audit CASA), connexion demandée seulement quand on active la sauvegarde, et un paragraphe ajouté à la politique de confidentialité dans la même pull request.

## Ce qui sort de l'appareil

Toujours à la suite d'un geste de l'utilisateur :

| Destination | Contenu | Quand |
|---|---|---|
| Open Food Facts | un code-barres | au scan d'un produit inconnu |
| Open Food Facts | le texte cherché | sur « Chercher dans Open Food Facts » |
| Fournisseur d'IA choisi | une photo ou un texte, avec la clé de l'utilisateur | à chaque analyse |
| Client de courriel de l'utilisateur | un rapport préparé | s'il l'envoie |

Rien d'autre : pas d'analytics, pas de vérification de mise à jour, pas de « ping » au démarrage. Le scan décode localement (zxing-cpp), sans service Google. Les requêtes à Open Food Facts ne portent aucun identifiant d'utilisateur. Toutes les adresses intégrées sont en HTTPS.

Le formulaire « Sécurité des données » de la Play Console en découle, avec la définition de Google : **toute donnée qui quitte l'appareil par l'application est collectée**, même vers un service tiers, même sans jamais passer par un serveur du projet. Les photos, les phrases et les recherches sont donc **collectées**. Elles ne sont **pas partagées** : chaque envoi suit un geste de l'utilisateur, vers un service qu'il a choisi, ce que Google exclut du partage. Le rapport et la sauvegarde ne comptent pas : ils partent par une autre application, que l'utilisateur choisit. Les réponses à donner, champ par champ, sont dans [`fiche-play-store.md`](../tooling/fiche/fiche-play-store.md#sécurité-des-données). Un nouvel envoi change ce tableau, la politique et ces réponses dans la même pull request.

## Suppression

« Effacer toutes mes données », dans les réglages, vide la base, les photos, les préférences, les clés et la copie de sécurité, après une double confirmation. Désinstaller efface aussi tout.
