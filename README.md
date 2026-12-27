# Astre

Une carte du ciel en temps réel pour Android 13 et plus, hors ligne et sans compte.

L'appli montre le ciel du lieu choisi, orienté par le téléphone ou au doigt. L'arc du bas fait voyager dans la nuit : on glisse l'étoile, on lance la lecture accélérée ou on choisit une date. La nuit rouge préserve la vue dans le noir. Toucher un astre, ou le chercher, ouvre sa fiche ; « Me guider » y mène.

## Étapes manuelles

### Les 4 secrets de signature

À créer une seule fois, dans le dépôt GitHub : Settings, Secrets and variables, Actions. S'ils existent déjà, n'y touche pas : changer de clé bloquerait les mises à jour.

1. Crée la clé (Java requis), en choisissant un mot de passe :

   ```sh
   keytool -genkeypair -v -keystore astre.jks -storetype PKCS12 -alias astre -keyalg RSA -keysize 4096 -validity 10000
   ```

2. Enregistre les secrets :

   | Secret | Valeur |
   |---|---|
   | `KEYSTORE_BASE64` | le résultat de `base64 -w0 astre.jks` (sur Mac : `base64 -i astre.jks`) |
   | `KEYSTORE_PASSWORD` | le mot de passe choisi |
   | `KEY_ALIAS` | `astre` |
   | `KEY_PASSWORD` | le même mot de passe |

3. Garde `astre.jks` et son mot de passe en lieu sûr, hors du dépôt. Sans eux, plus aucune mise à jour ne pourra s'installer par-dessus l'appli.

### Première installation

1. Sur le téléphone, ouvre la page Releases du dépôt et télécharge `Astre-vX.Y.Z.apk`.
2. Ouvre le fichier et autorise l'installation depuis cette source quand Android le demande.

## Build local

Il faut un JDK 17 ou plus récent et le SDK Android 37.1, indiqué dans `local.properties` (`sdk.dir=…`).

```sh
./gradlew testDebugUnitTest lintDebug assembleRelease
```

- Captures d'écran : `app/build/captures/`
- APK non signé : `app/build/outputs/apk/release/`. Pour essayer sur un téléphone : `./gradlew installDebug`.

Les données du ciel (`app/src/main/assets/`) sont déjà dans le dépôt. Pour les refaire : `python3 tools/build_assets.py`, avec Python 3 et Pillow. Le script télécharge ses sources.

Pour publier, change `VERSION` et ajoute la section correspondante dans `CHANGELOG.md` : la fusion sur `main` crée la release.

## Choix simples

- **Le ciel ignore le thème clair ou sombre et les couleurs dynamiques.** Il prend les couleurs de l'heure affichée ; les commandes posées dessus restent sombres et les icônes système claires. Seuls les panneaux (lieu, date) suivent le thème.
- **La lumière du ciel est calculée** (diffusion par l'air, ozone, ombre de la Terre), puis exposée comme une photo : une nuit réelle serait presque noire. La lueur dorée du couchant est accentuée. La Lune éclaire peu le ciel, mais cache les étoiles les plus faibles.
- **Le jour, constellations et planètes restent devinées** en blanc très pâle, pour savoir où elles sont.
- **Les montagnes sont inventées**, toujours les mêmes. Ce qui passe derrière elles ou sous l'horizon est atténué, pas caché.
- **Le Soleil, la Lune et les planètes sont grossis** tant que le zoom ne les montre pas à leur vraie taille. La phase de la Lune, son inclinaison et celle des anneaux de Saturne sont justes.
- **Les couleurs des étoiles sont renforcées**, sinon elles paraîtraient toutes blanches.
- **La réfraction n'est pas dessinée** : l'écart, un demi-degré au ras de l'horizon, est caché par les montagnes.
- **Le ciel se tourne au doigt sans roulis** : l'horizon reste droit, et la visée s'arrête à 89° de hauteur.
- **Paris tant qu'aucun lieu n'est choisi**, signalé en doré à l'écran. L'autorisation de position n'est demandée que par le bouton « Ma position ».
- **Position approximative seulement**, à quelques kilomètres près : le ciel n'y change pas de façon visible. Le nom affiché est celui de la ville voisine.
- **Les villes sont suivies de leur région** en France, de leur pays ailleurs, et non du département.
- **Les heures sont celles du téléphone**, même pour un lieu lointain : l'arc de Tokyo vu de France se lit à l'heure française.
- **L'arc montre une nuit à la fois**, du coucher au lever du Soleil ; le jour est serré aux deux bouts. Dès le lever, il passe à la nuit suivante. Sans coucher ni lever, près des pôles, il va de midi à midi.
- **Un voyage de plus de deux jours garde la lumière du départ** jusqu'à l'arrivée : jours et nuits clignoteraient.
- **En nuit rouge, les barres système sont cachées**, car Android ne permet pas de les teinter ; un glissement depuis le bord les rappelle. Le clavier garde ses couleurs.
- **L'invitation à étalonner la boussole s'efface au bout de 20 secondes**, car certaines boussoles restent imprécises.
- **Écran de démarrage du système**, sans la bibliothèque core-splashscreen, inutile à partir d'Android 13.
- **Captures sur Android 15 simulé** (SDK 35) : les SDK suivants demandent le JDK 21, et la CI utilise le 17.
- **L'altitude du lieu est ignorée.** Les levers et couchers sont ceux d'un horizon de mer ; une montagne les décale de plusieurs minutes de toute façon.
- **Les hauteurs ne comptent pas la réfraction**, sauf pour les levers et couchers. Au ras de l'horizon, un astre paraît un demi-degré plus haut que calculé.
- **Le mouvement des étoiles est figé en 2026.5**, et l'aberration annuelle ignorée : moins de 0,01° d'écart.
- **Heure idéale d'un astre** : le moment où il est le plus haut quand le ciel est assez sombre pour lui. Lune et Vénus dès le coucher du Soleil ; étoiles brillantes quand le Soleil est 6° sous l'horizon ; étoiles moyennes 12° ; les plus faibles 15°. En dessous de 3° de hauteur, rien n'est proposé.
- **Le rayon des étoiles est un ordre de grandeur**, déduit de leur couleur et de leur éclat : juste à 10 % près pour Sirius, à un facteur 2 près pour les géantes rouges.
- **La Voie lactée est dessinée** : cinq contours réels, floutés, plus un grain et des volutes inventés.

- **Toucher le ciel choisit l'astre le plus en vue** à moins de 24 dp du doigt : le Système solaire d'abord, puis l'éclat. Les compagnons d'une étoile double ne se choisissent pas. Ce qui n'est pas affiché ne se touche pas.
- **Les portraits de la Lune, de Mars et de Mercure viennent de vraies cartes** ; ceux des autres planètes et des étoiles sont dessinés. Phase, inclinaison et face visible sont calculées pour tous. Une planète est montrée telle qu'on la verrait d'ici, zénith en haut.
- **La Grande Tache rouge est toujours de notre côté** : sa vraie place dérive et demanderait des mesures récentes. Les nuages et les surfaces bougent bien plus vite qu'en vrai, et les taches du Soleil sont inventées.
- **Le type d'une étoile est déduit de sa couleur et de son éclat**, pas de son spectre : les cas limites peuvent différer d'un livre à l'autre.
- **Une étoile au rayon inconnu ne montre pas de comparaison** avec le Soleil.
- **La meilleure période d'une constellation est le mois où elle culmine vers 22 h** ; elle n'est pas donnée si elle ne se lève jamais.
- **Le guidage suit le plus court chemin tant que l'astre est devant.** Derrière soi, la flèche fait tourner sur place plutôt que passer par-dessus la tête.
- **Le viseur se verrouille à 3 % du champ**, entre 0,3 et 2,5°, et lâche un peu plus loin pour ne pas clignoter.
- **Avec la fiche ouverte, le ciel ne se recentre qu'en navigation au doigt** : quand le téléphone tient la vue, elle reste où il pointe.

## Sources et licences

Les textes complets sont dans `app/src/main/assets/licences/`.

- Étoiles : [HYG Database v4.1](https://github.com/astronexus/HYG-Database) de David Nash, licence CC BY-SA 4.0. Modifié : étoiles jusqu'à la magnitude 6,5, positions avancées à 2026.5, noms en français, format binaire. `etoiles.bin` et `noms.txt` restent sous CC BY-SA 4.0.
- Constellations et contours de la Voie lactée : [d3-celestial](https://github.com/ofrohn/d3-celestial) d'Olaf Frohn, licence BSD à 3 clauses. Noms français retouchés, tracés rattachés aux étoiles de HYG.
- Carte de la Lune (`lune.webp`) : Ruslan Kabatsayev, d'après les images LROC WAC de la NASA, licence CC BY-SA 4.0. Réduite ; reste sous CC BY-SA 4.0 (texte dans `HYG-CC-BY-SA-4.0.txt`).
- Carte de Mercure (`mercure.webp`) : Oleg Pluton (Helleformer), licence CC BY 4.0. Réduite (texte dans `GeoNames-CC-BY-4.0.txt`).
- Carte de Mars (`mars.webp`) : NASA/JPL-Caltech, par David Seal. Réduite.
- Ces trois cartes sont prises dans [Stellarium](https://github.com/Stellarium/stellarium) v25.3.
- Villes : [GeoNames](https://www.geonames.org), licence CC BY 4.0, par le paquet [geonamescache](https://github.com/yaph/geonamescache) 3.0.2. Modifié : choix selon la population, noms en français, format binaire.
- Positions du Soleil, de la Lune et des planètes : [Astronomy Engine](https://github.com/cosinekitty/astronomy) de Don Cross, licence MIT, copié sans modification.
- Couleur et taille des étoiles : formules de Ballesteros (2012), Kim et al. (2002), Flower (1996) et Torres (2010).
- Valeurs de référence des tests (`app/src/test/resources/`) : [JPL Horizons](https://ssd.jpl.nasa.gov/horizons/) pour le Système solaire, SOFA/ERFA via [astropy](https://www.astropy.org) pour les étoiles.
- Police [Jost](https://github.com/indestructible-type/Jost), licence SIL OFL 1.1, texte dans `app/src/main/assets/licences/Jost-OFL.txt`.
- Lumière du ciel : modèle de diffusion simple d'après Hillaire (2020), masse d'air de Rozenberg (1966).
