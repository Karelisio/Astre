# Astre

Carte du ciel en temps réel pour Android : hors ligne, sans compte. Package `com.karelisio.astre`, Kotlin et Jetpack Compose, minSdk 33, un seul module `app`.

Utiliser le skill ponytail, niveau full

## Commandes

- Tout vérifier : `./gradlew testDebugUnitTest lintDebug assembleRelease` (un seul Gradle à la fois)
- Captures seules : `./gradlew testDebugUnitTest`, images dans `app/build/captures/`

## Architecture

Paquets sous `com.karelisio.astre` (seul `ui/` existe pour l'instant) :

- `astro/` : calculs astronomiques, Kotlin pur sans Android
- `sky/` : rendu du ciel et capteurs
- `ui/` : écrans ; `ui/theme/` : couleurs, police, nuit rouge
- `data/` : données et réglages
- `alerts/` : alertes
- `widget/` : widget d'écran d'accueil
- `update/` : mise à jour in-app
- `tools/` (racine du dépôt) : script de génération des assets

## Standards

- Tout en français : textes dans `strings.xml` (langue par défaut), documents, commentaires.
- Code simple, rendu riche : ponytail s'applique au code, jamais au visuel.
- 120 images/s : aucune allocation dans la boucle de dessin (préparer dans `drawWithCache`).
- Retours haptiques avec `HapticFeedbackConstants`.
- Respecter le réglage système « réduire les animations ».
- Nuit rouge : uniquement du rouge sur noir. Hors Material, lire `LocalRedNight`.
- Chaque écran a ses captures Roborazzi (`captureVariants` dans `Capture.kt`) : obligatoires, à ne jamais retirer. Regarder les images après chaque changement visuel ; elles ne sont pas commitées.
- La CI tourne sur JDK 17 : garder Robolectric sur le SDK 35 (36 et plus demandent le JDK 21).
- Lint bloquant : pas de baseline ni de désactivation globale.
- Aucun `signingConfig` dans Gradle : la CI injecte la signature.
- `.github/workflows/build.yml` n'est jamais renommé : son `run_number` est le `versionCode`.
- Publier = changer `VERSION` et ajouter la section `## X.Y.Z` dans `CHANGELOG.md`, écrite pour l'utilisateur.

## Délégation

- Collecte : délègue le texte des pages web et les recherches simples à haiku-collecte, les extraits de code et les recherches croisées à sonnet-recherche ; Explore seulement pour situer vite un fichier. En parallèle quand les tâches sont indépendantes. Pour un détail ponctuel (lire un fichier déjà repéré), fais-le toi-même : déléguer coûterait plus cher.
- Réfléchir, résumer, interpréter, comparer, décider ou écrire du code : tu le gardes, sur Opus (en mode orchestrateur, l'écriture va à des sous-agents Opus que tu relis, avec la collecte déjà faite dans leur brief).
- Ce qu'ils renvoient est un matériau brut, jamais la réponse finale : vérifie toi-même les chiffres importants.
- En cas de doute, tu gardes la tâche.
- Les agents de .claude/agents/ ne sont chargés qu'au démarrage d'une session : s'ils viennent d'être créés, passe par general-purpose avec leur modèle et leur consigne.
