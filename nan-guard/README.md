# NaN Guard (`nan_guard`)

Petit mod Fabric fait maison (créé avec Claude) pour le modpack **Cobblemon Academy 2.0**.
Il empêche une entité (joueur, Pokémon…) d'avoir une position ou une vitesse `NaN`, un bug qui cassait la caméra et forçait à relancer le jeu.

| | |
|---|---|
| Fichier | `nan-guard-1.1.0.jar` (≈ 7 Ko) |
| Mod id | `nan_guard` |
| Version | 1.1.0 |
| Licence | MIT |
| Package Java | `fr.nanguard` |
| Côté | **hôte ET chaque joueur** (`environment: *`) |
| Minecraft | 1.21.1 · Fabric Loader ≥ 0.15.0 · Java ≥ 17 |
| Dépendances | aucune (pas besoin de Fabric API) |

> Les sources ne sont pas dans le jar (classes compilées uniquement). Ces notes sont tirées du contenu du jar.

## Ce que fait le mod

Trois mixins (`nan_guard.mixins.json`) :

- **`EntityNanGuardMixin`** (commun, sur `Entity`) : annule tout appel qui mettrait une coordonnée ou une vitesse non finie (`setPos`, `setPosRaw`, `absMoveTo`, `moveTo`, `setDeltaMovement`…). Log : `Position invalide (NaN) bloquee pour : <classe>`.
- **`CameraNanGuardMixin`** (client, sur `Camera`) : refuse une position de caméra NaN. Log : `Position de camera NaN bloquee`.
- **`ClientTickNanGuardMixin`** (client, sur `MinecraftClient.tick`) : si le joueur ou la caméra a quand même des valeurs NaN, corrige les anciennes positions et **recharge le rendu tout seul (équivalent F3+A)**, avec un délai entre deux rechargements. Log : `[NaN Guard] NaN detecte sur le joueur/la camera : rechargement du rendu (F3+A auto)`.

`NanGuardState` regroupe le test `Double.isFinite` et limite la fréquence des logs.

Les mixins sont en `required: false` / `defaultRequire: 0` : si une cible change, le mod ne fait pas planter le jeu.

## Installation

Mettre le jar dans `mods/` **sur le serveur/l'hôte et chez tous les joueurs**. Aucune config.
