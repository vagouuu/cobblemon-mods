# Validation de Cobble Safari 1.1.0

Vérifications locales du 19 décembre 2026, sur Minecraft 1.21.1 et Java 21.

## Améliorations livrées

- Interface française, noms et descriptions des huit zones, directions depuis le pavillon.
- Prolongation payante depuis le gardien ou `/cobblesafari extend`, sans déplacement ni nouvelle distribution de Balls.
- Compteurs de Balls et de captures, détail des prises rares et chromatiques, bilan à la sortie.
- Vérification de l'inventaire avant paiement, offres de paiement à usage unique et invalidation des menus devenus obsolètes.
- Correction de l'expiration à la déconnexion, préservation des Balls personnelles et protection contre les seaux.
- Conservation des chapitres FTB personnalisés. À l'installation du chapitre fourni, les récompenses en tickets deviennent de l'or si les tickets sont absents et que la monnaie est disponible.
- Rechargement de configuration refusé en cas de valeurs invalides, avec conservation de la configuration précédente.

## Périmètre des tests

**Résultat : compilation réussie et 15 tests serveur sur 15 réussis**, y compris lors du second lancement avec une installation neuve du chapitre FTB (`gradlew build runPackSelftest`). Le [rapport brut](selftest-production.txt) est conservé avec cette documentation. Les huit chemins totalisent 4 778 positions contrôlées : toutes sont sur le chemin, sans marche supérieure à un bloc. Le JAR publié ne contient ni les classes de test ni l'automatisation du client.

Les tests utilisent des mondes neufs sous `build/selftest`. L'instance CurseForge et ses sauvegardes personnelles n'ont pas été modifiées.

Le serveur de test de production utilise le JAR remappé du Safari et les mods locaux : Cobblemon 1.8.1, Fabric API 0.116.7, Numismatic Overhaul 0.3.5, FTB Quests 2101.1.35, Regions Unexplored 0.5.6.1 et Oh The Biomes We've Gone 2.4.6, avec leurs dépendances. Il ne reproduit pas l'ensemble des mods du pack.

Les scénarios couvrent le paiement, les visites, les prolongations, les règles de capture et de combat, les découvertes, les PNJ, les chemins, les biomes, les apparitions par zone et le retour après expiration ou mort. Le contrôle Numismatic exerce les pièces d'or, la bourse et la monnaie rendue en pièces d'argent. Le contrôle Ranger inspecte le message FTB envoyé et l'identifiant du chapitre ouvert.

Une installation neuve du chapitre FTB a également été vérifiée : 26 quêtes chargées, récompenses de tickets remplacées par l'or Numismatic, aucune référence restante à un ticket Academy absent ou à `ftbquests:missing_item`. Un lancement avec le chapitre existant a confirmé sa conservation.

Les 103 références de décor Regions Unexplored et les 61 références BWG ont été trouvées. Les 193 entrées d'apparition, représentant 163 espèces, ont été vérifiées contre les données Cobblemon et CCC disponibles dans le pack. Le parcours des chemins est également contrôlé dans le monde généré avec les mods de végétation.

## Contrôle visuel

`runAutoshot` a terminé avec succès dans le client de développement, en français. Les quatre vues ont été inspectées à 1280 × 720, échelle d'interface 3 :

| HUD | Gardien |
|---|---|
| ![HUD](screenshots/v1_1/hud.png) | ![Gardien](screenshots/v1_1/warden.png) |

| Prolongation | Entrée |
|---|---|
| ![Prolongation](screenshots/v1_1/extend.png) | ![Entrée](screenshots/v1_1/gate.png) |

Ces captures utilisent du papier et des pépites comme objets de test, en mode créatif. Le bouton Quêtes y est désactivé parce que ce client de développement ne charge pas FTB Quests. L'intégration FTB est contrôlée séparément sur le serveur de production de test.

## Limites et installation

Le fournisseur d'objets Academy est absent de l'installation locale examinée : le ticket Academy réel et son composant de rang n'ont donc pas été testés en exécution. Le cycle ticket est testé avec un objet de substitution. Le paiement Numismatic fonctionne sans ce fournisseur.

Un chapitre FTB déjà personnalisé garde ses récompenses, y compris d'éventuelles références à des objets absents du pack. L'adaptation vers l'or concerne uniquement le modèle fourni lors de son installation.

Installer `build/libs/cobblesafari-1.1.0.jar` dans `mods` sur le serveur et chaque client, en remplaçant l'ancien JAR. Les deux côtés doivent utiliser la même version. Les panneaux déjà générés conservent leur texte ; `admin rebuildhub` reconstruit tout le pavillon et ne doit être utilisé que si cette reconstruction est souhaitée.
