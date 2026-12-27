# Astre

Une carte du ciel en temps réel pour Android 13 et plus, hors ligne et sans compte.

Pour l'instant, l'appli contient son socle (thème, icône, accueil provisoire) et son cœur de calcul : étoiles, astres, levers et couchers. La carte du ciel n'est pas encore affichée.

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

- **Le ciel reste sombre en thème clair.** L'accueil passe alors à l'heure bleue, et les icônes système restent claires.
- **Le ciel n'utilise pas les couleurs dynamiques.** Elles s'appliquent aux composants Material ; le bleu nuit et l'or font l'identité d'Astre.
- **L'accueil montre un vrai ciel.** Véga est posée sur le cercle qu'elle décrit autour du pôle céleste, avec le Cygne, le Dragon ou la Petite Ourse à leur place.
- **Écran de démarrage du système**, sans la bibliothèque core-splashscreen, inutile à partir d'Android 13.
- **Captures sur Android 15 simulé** (SDK 35) : les SDK suivants demandent le JDK 21, et la CI utilise le 17.
- **L'altitude du lieu est ignorée.** Les levers et couchers sont ceux d'un horizon de mer ; une montagne les décale de plusieurs minutes de toute façon.
- **Les hauteurs ne comptent pas la réfraction**, sauf pour les levers et couchers. Au ras de l'horizon, un astre paraît un demi-degré plus haut que calculé.
- **Le mouvement des étoiles est figé en 2026.5**, et l'aberration annuelle ignorée : moins de 0,01° d'écart.
- **Heure idéale d'un astre** : le moment où il est le plus haut quand le ciel est assez sombre pour lui. Lune et Vénus dès le coucher du Soleil ; étoiles brillantes quand le Soleil est 6° sous l'horizon ; étoiles moyennes 12° ; les plus faibles 15°. En dessous de 3° de hauteur, rien n'est proposé.
- **Le rayon des étoiles est un ordre de grandeur**, déduit de leur couleur et de leur éclat : juste à 10 % près pour Sirius, à un facteur 2 près pour les géantes rouges.
- **La Voie lactée est dessinée** : cinq contours réels, floutés, plus un grain inventé.

## Sources et licences

Les textes complets sont dans `app/src/main/assets/licences/`.

- Étoiles : [HYG Database v4.1](https://github.com/astronexus/HYG-Database) de David Nash, licence CC BY-SA 4.0. Modifié : étoiles jusqu'à la magnitude 6,5, positions avancées à 2026.5, noms en français, format binaire. `etoiles.bin` et `noms.txt` restent sous CC BY-SA 4.0.
- Constellations et contours de la Voie lactée : [d3-celestial](https://github.com/ofrohn/d3-celestial) d'Olaf Frohn, licence BSD à 3 clauses. Noms français retouchés, tracés rattachés aux étoiles de HYG.
- Positions du Soleil, de la Lune et des planètes : [Astronomy Engine](https://github.com/cosinekitty/astronomy) de Don Cross, licence MIT, copié sans modification.
- Couleur et taille des étoiles : formules de Ballesteros (2012), Kim et al. (2002), Flower (1996) et Torres (2010).
- Valeurs de référence des tests (`app/src/test/resources/`) : [JPL Horizons](https://ssd.jpl.nasa.gov/horizons/) pour le Système solaire, SOFA/ERFA via [astropy](https://www.astropy.org) pour les étoiles.
- Police [Jost](https://github.com/indestructible-type/Jost), licence SIL OFL 1.1, texte dans `app/src/main/assets/licences/Jost-OFL.txt`.
- Positions des étoiles de l'accueil : valeurs arrondies saisies à la main (J2000), à but décoratif.
