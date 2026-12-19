# Cobble Safari Zone — résumé (FR)

Résumé en français. Mod Fabric fait maison (créé avec Claude) pour le modpack **Cobblemon Academy 2.0**.

Documentation complète (EN), sources et compilation : [README.md](README.md).

Ajoute une dimension « Zone Safari » avec 8 zones, une entrée payante, des règles façon Safari Pokémon et des quêtes FTB.

| | |
|---|---|
| Fichier | `cobblesafari-1.0.0.jar` (≈ 280 Ko) |
| Mod id | `cobblesafari` |
| Version | 1.0.0 |
| Auteur | vagouuu |
| Package Java | `com.vagouuu.cobblesafari` |
| Côté | client **et** serveur (`environment: *`) |
| Minecraft | 1.21.1 · Fabric Loader ≥ 0.16.0 · Java ≥ 21 |
| Dépendances | Fabric API, Cobblemon ≥ 1.7.0 |
| Recommandés | Numismatic Overhaul (paiement en Gold), FTB Quests (chapitre de quêtes) |

## Fonctionnement

1. **Portail Safari** (`cobblesafari:safari_portal`, bloc posable en créatif) : on marche dedans → écran d'entrée.
2. **Entrée** : payer avec un **Safari Ticket** (`academy:safari_ticket_base`, ×1) ou de l'**Or** Numismatic (`numismatic-overhaul:gold_coin`, ×1, bourse et pièces équivalentes acceptées).
3. **Session de 30 min** : 32 Safari Balls données à l'entrée (reprises à la sortie), HUD avec le temps restant, avertissements à 10 min, 5 min, 2 min, 1 min, 30 s puis 10 → 1 s.
4. **Règles** dans la dimension : seules les Safari Balls marchent, pas de combats, terrain protégé (bypass en créatif).
5. **Fin** : temps écoulé, sortie via le Garde (PNJ) ou `/cobblesafari leave` → retour au point d'entrée. Une session interrompue (déconnexion) reprend au retour.
6. **Annonces** : spawn d'un Pokémon rare ou shiny annoncé dans le chat avec la zone.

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

**PNJ du hub** : *Safari Warden* (guide : temps restant, balls, zones découvertes, bouton Quitter) et *Safari Ranger* (donne les quêtes).

## Progression

- **Succès** : découvrir chaque zone (`explore/*`), capturer dans chaque zone (`capture/zone_*`), capturer un rare, un shiny, et un succès par Pokémon rare (≈ 64 : Absol, Dragonite, Gible, Mew, Arceus, les Paradoxes…).
- **Stats** : visites, captures, captures rares, zones découvertes.
- **FTB Quests** : le mod installe tout seul un chapitre « Safari Zone » (`cobblesafari_extras/ftbquests/safari_zone.snbt`, id `5AFA212C00000001`).

## Commandes

Joueurs :
- `/cobblesafari menu` · `/cobblesafari quests` · `/cobblesafari time` · `/cobblesafari leave`

Admin (`/cobblesafari admin …`, OP) :
- `grant <player> [minutes]` : visite gratuite (ou temps en plus si déjà dedans)
- `addtime <player> <±minutes>` : ajuster une session en cours
- `end <player>` : terminer une session
- `gate` : ouvrir l'écran d'entrée (test) · `hub` : aller au hub sans session
- `rebuildhub` : replacer le hub, panneaux et PNJ · `reload` : recharger `config.json`

## Configuration (`config/cobblesafari/`)

- `config.json` : durée de session, ticket et or (item, coût, activé), Safari Balls (nombre, balls autorisées), règles, paliers d'avertissement, liste des Pokémon rares, annonces, chapitre FTB.
- `zones.json` : seed, hub (position du point d'arrivée et des PNJ), rayons, chemins, définition des 8 zones (biome, relief, blocs des chemins/ponts/lanternes). **Redémarrage requis** après modification (`reload` ne le recharge pas).
- `client.json` : position du HUD (`hudAnchor`, décalages, affichage du nom de zone).
