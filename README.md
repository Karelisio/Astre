# Astre

Une carte du ciel en temps réel pour Android 13 et plus, hors ligne et sans compte.

Pour l'instant, l'appli contient son socle : thème, icône et un accueil provisoire. La carte du ciel n'est pas encore là.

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

Il faut un JDK 17 ou plus récent et le SDK Android 37, indiqué dans `local.properties` (`sdk.dir=…`).

```sh
./gradlew testDebugUnitTest lintDebug assembleRelease
```

- Captures d'écran : `app/build/captures/`
- APK non signé : `app/build/outputs/apk/release/`. Pour essayer sur un téléphone : `./gradlew installDebug`.

Pour publier, change `VERSION` et ajoute la section correspondante dans `CHANGELOG.md` : la fusion sur `main` crée la release.

## Choix simples

- **Le ciel reste sombre en thème clair.** L'accueil passe alors à l'heure bleue, et les icônes système restent claires.
- **Le ciel n'utilise pas les couleurs dynamiques.** Elles s'appliquent aux composants Material ; le bleu nuit et l'or font l'identité d'Astre.
- **L'accueil montre un vrai ciel.** Véga est posée sur le cercle qu'elle décrit autour du pôle céleste, avec le Cygne, le Dragon ou la Petite Ourse à leur place.
- **Écran de démarrage du système**, sans la bibliothèque core-splashscreen, inutile à partir d'Android 13.
- **Compose 1.12.1** (BOM 2026.09.00) : la version 1.13 demande le SDK 37.1. Material 3 est fixé à 1.5.0.
- **Captures sur Android 15 simulé** (SDK 35) : les SDK suivants demandent le JDK 21, et la CI utilise le 17.

## Sources et licences

- Police [Jost](https://github.com/indestructible-type/Jost), licence SIL OFL 1.1, texte dans `app/src/main/assets/licences/Jost-OFL.txt`.
- Positions des étoiles de l'accueil : valeurs arrondies saisies à la main (J2000), à but décoratif.
