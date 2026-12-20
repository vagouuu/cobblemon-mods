# Cobble Safari Zone — résumé (FR)

Résumé en français. Mod Fabric fait maison (créé avec Claude) pour le modpack **Cobblemon Academy 2.0**.

Documentation complète (EN), sources et compilation : [README.md](README.md).

Ajoute une dimension « Zone Safari » avec 8 zones, une entrée payante, des règles façon Safari Pokémon et des quêtes FTB.

| | |
|---|---|
| Fichier | `cobblesafari-1.1.0.jar` |
| Mod id | `cobblesafari` |
| Version | 1.1.0 |
| Auteur | vagouuu |
| Package Java | `com.vagouuu.cobblesafari` |
| Côté | client **et** serveur (`environment: *`) |
| Minecraft | 1.21.1 · Fabric Loader ≥ 0.16.0 · Java ≥ 21 |
| Dépendances | Fabric API, Cobblemon ≥ 1.7.0 |
| Recommandés | Numismatic Overhaul (paiement en Gold), FTB Quests (chapitre de quêtes) |

## Installer la version 1.1

Voir le [rapport de validation et les captures des nouveaux écrans](docs/VALIDATION-FR.md).

Utilisez le même fichier `cobblesafari-1.1.0.jar` dans le dossier `mods` du serveur et de chaque client. Retirez la version précédente avant de relancer Minecraft. Les nouveaux écrans échangent des données supplémentaires avec le serveur. Les sauvegardes des visites en cours restent compatibles.

Le portail, les menus, les annonces et les zones intégrées suivent la langue du client. Les panneaux déjà posés gardent leur ancien texte. La commande admin `/cobblesafari admin rebuildhub` reconstruit tout le pavillon, y compris les panneaux et les PNJ.

## Fonctionnement

1. **Portail Safari** (`cobblesafari:safari_portal`, bloc posable en créatif) : on marche dedans → écran d'entrée.
2. **Entrée** : payer avec un **Safari Ticket** (`academy:safari_ticket_base`, ×1) ou de l'**Or** Numismatic (`numismatic-overhaul:gold_coin`, ×1, bourse et pièces équivalentes acceptées).
3. **Session de 30 min** : 32 Safari Balls données à l'entrée (reprises à la sortie), HUD avec le temps restant, avertissements à 10 min, 5 min, 2 min, 1 min, 30 s puis 10 → 1 s.
4. **Règles** dans la dimension : seules les Safari Balls marchent, pas de combats, terrain protégé (bypass en créatif).
5. **Fin** : temps écoulé, sortie via le Garde (PNJ) ou `/cobblesafari leave` → retour au point d'entrée. Une session interrompue (déconnexion) reprend au retour.
6. **Annonces** : spawn d'un Pokémon rare ou shiny annoncé dans le chat avec la zone.
7. **Prolongation** — ouvrez le menu du gardien ou tapez `/cobblesafari extend`, puis confirmez le paiement par ticket ou en or. Le tarif et la durée sont ceux de l’entrée. Vous restez sur place avec votre stock actuel de Balls. Réglez `allowTimeExtension` sur `false` pour désactiver cette option.
8. **Bilan** — le HUD affiche les Balls en inventaire et les prises de la visite. Le gardien indique les captures rares et chromatiques. Le bilan de sortie inclut les nouvelles zones. Un chromatique peut compter aussi parmi les rares selon `shinyCountsAsRare`.

Gardez un emplacement libre pour les 32 Balls. Le serveur vérifie la place avant tout débit. Si l’objet de base est absent, le mod reconnaît aussi `academy:safari_ticket` avec le composant `academy:safari_ticket_entry` égal à `base`. Les tickets de rang supérieur ne sont pas consommés. Sans fournisseur de tickets, le paiement en or reste disponible avec Numismatic.

## Dimension et zones

Dimension `cobblesafari:safari`, générée sur mesure (seed 20261006) : un **hub** central (structure `hub.nbt`, rayon 34) entouré de 8 zones reliées par des chemins balisés (lanternes tous les 48 blocs), avec une clôture en bordure (rayon extérieur 768).

| Zone | Biome |
|---|---|
| Grasslands | plaines dorées, baobabs, kopjes |
| Forest | vieux bois, Pokémon Insecte |
| Wetlands | marais, cyprès géants, tourbe |
| Lake | lac, plage de sable blanc, palmiers |
| Canyon | roche rouge, rochers |
| Tundra | glace, pics, conifères |
| Volcano | cendres, lave, colonnes, évents |
| Jungle | bambous, arbres géants, piliers |

Chaque zone a son pool de spawn Cobblemon (`data/cobblesafari/spawn_pool_world/*.json`, plus `everywhere.json`).

**PNJ du hub** : le Gardien affiche les huit zones dès la première visite, leur direction depuis le pavillon, les découvertes et les compteurs. Il permet de prolonger la visite ou de confirmer une sortie anticipée. Le Ranger ouvre le chapitre Safari de FTB Quests.

## Progression

- **Succès** : découvrir chaque zone (`explore/*`), capturer dans chaque zone (`capture/zone_*`), capturer un rare, un shiny, et un succès par Pokémon rare (≈ 64 : Absol, Dragonite, Gible, Mew, Arceus, les Paradoxes…).
- **Stats** : visites, captures, captures rares, zones découvertes.
- **FTB Quests** — le chapitre fourni contient 26 quêtes et porte l’identifiant `5AFA212C00000001`. Sans ticket disponible, ses récompenses en tickets deviennent des pièces d’or si le paiement en or est disponible. Le mod installe le chapitre s’il manque et conserve les versions personnalisées par le pack ou le serveur, y compris leurs récompenses. Une mise à jour du chapitre d’origine crée une sauvegarde dans `config/cobblesafari/safari_zone.snbt.bak`.

## Commandes

Joueurs :
- `/cobblesafari menu` · `/cobblesafari quests` · `/cobblesafari time` · `/cobblesafari extend` · `/cobblesafari leave`

Admin (`/cobblesafari admin …`, OP) :
- `grant <player> [minutes]` : visite gratuite (ou temps en plus si déjà dedans)
- `addtime <player> <±minutes>` : ajuster une session en cours
- `end <player>` : terminer une session
- `gate` : ouvrir l'écran d'entrée (test) · `hub` : aller au hub sans session
- `rebuildhub` : replacer le hub, panneaux et PNJ · `reload` : recharger `config.json`

## Configuration (`config/cobblesafari/`)

- `config.json` : durée de session, ticket et or (item, coût, activé), Safari Balls (nombre, balls autorisées), règles, paliers d'avertissement, liste des Pokémon rares, annonces, chapitre FTB.
- `zones.json` : seed, hub (position du point d'arrivée et des PNJ), rayons, chemins, définition des 8 zones (biome, relief, blocs des chemins/ponts/lanternes). **Redémarrage requis** après modification (`reload` ne le recharge pas).
- `client.json` — position du HUD (`hudAnchor`, décalages), affichage de la zone (`showZoneName`) et des compteurs (`showCounters`).
