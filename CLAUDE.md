# Astre

Carte du ciel en temps réel pour Android : utilisable hors ligne, sans compte. Package `com.karelisio.astre`, Kotlin et Jetpack Compose, minSdk 33, un seul module `app`.

Utiliser le skill ponytail, niveau full

## Commandes

- Tout vérifier : `./gradlew testDebugUnitTest lintDebug assembleRelease` (un seul Gradle à la fois)
- Captures seules : `./gradlew testDebugUnitTest`, images dans `app/build/captures/`

## Architecture

Paquets sous `com.karelisio.astre` :

- `astro/` : calculs astronomiques, Kotlin pur sans Android. `Target` : un astre ou une constellation ; `Course` : son trajet de la nuit ; `Iss.kt` : passages (`Sgp4`) ; `tonight()` : tout ce que vaut la nuit, pour l'écran et le widget. Directions en équatorial J2000, `Sky.matrix` les amène en x est, y nord, z haut
- `sky/` : rendu du ciel et capteurs. `SkyState` porte l'heure (doigt, voyage animé, lecture ; `Glide`, `Cycle`), le lieu et la vue ; `Tracing.kt` : tracé d'une constellation, onde du verrouillage ; `Pilot` oriente `Viewpoint` (téléphone, doigts, recalage) ; `Lens` et `Immersion` accordent champ et projection à l'image de l'appareil photo ; `SkyPainter` dessine le fond AGSL (`SkyShader`), puis `SkyMesh` et les noms ; `PortraitPainter` peint un astre, `Bearing` calcule la flèche du guidage
- `ui/` : écrans, `TimeArcPanel` (arc du temps), `TargetSheet` (fiche), `SearchSheet`, `Guide`, `CameraView`, `TonightScreen` et sa `Frieze`, `SettingsScreen`, `Welcome`, `Access` (autorisations), `Flight` (l'astre passe du ciel à sa fiche), `Kindle` (démarrage), `Motion` (gestes communs ; les ressorts viennent de `motionScheme`, jamais d'ailleurs), `TonightWords` (ses mots, partagés avec le widget) ; `ui/theme/` : couleurs, police, nuit rouge
- `data/` : réglages (`SettingsStore`), villes hors ligne, position, recherche tolérante aux fautes (`Fuzzy.kt`), réseau (`Online` : orbite et nuages ; `Source` : cache et délai entre deux demandes, à ne pas raccourcir)
- `alerts/` : alertes de passage (`Alerts.plan` pose l'alarme, `ring` décide) ; `widget/` : widget Glance (`Plan` choisit, `Art` dessine, `refreshWidgets` après tout changement) ; `Link.kt` : ce qu'ouvrent widget et notifications ; `update/` : mise à jour in-app (`Updater` et ses `Stage`)
- `tools/build_assets.py` : génère les données de `assets/`, à ne jamais éditer à la main ; décrit leur format
- `io.github.cosinekitty.astronomy` : Astronomy Engine copié tel quel, à ne pas modifier

## Standards

- Tout en français : textes dans `strings.xml` (langue par défaut), documents, commentaires.
- Code simple, rendu riche : ponytail s'applique au code, jamais au visuel.
- 120 images/s : aucune allocation dans la boucle de dessin (`SkyMeshTest` et `MovementTest` le vérifient), et l'horloge d'images n'invalide que le dessin.
- Retours haptiques toujours par `View.feel` (`Haptics.kt`), avec `HapticFeedbackConstants`.
- Respecter le réglage système « réduire les animations ».
- Nuit rouge : uniquement du rouge sur noir. Hors Material, lire `LocalRedNight`. Fenêtre à part (panneau, dialogue) : y appeler `RedNightBars`. Sur le ciel : `OverSkyTheme`.
- Chaque écran a ses captures Roborazzi (`captureVariants` dans `Capture.kt`) : obligatoires, à ne jamais retirer. Regarder les images après chaque changement visuel ; elles ne sont pas commitées. Un mouvement se juge arrêté à des instants choisis (`MotionTest`).
- La CI tourne sur JDK 17 : garder Robolectric sur le SDK 35 (36 et plus demandent le JDK 21).
- `app/src/test/resources/` : valeurs publiées (JPL, SOFA, Skyfield, Vallado). Ne jamais les ajuster au code : un écart s'explique.
- Lint bloquant : pas de baseline ni de désactivation globale.
- Source ou bibliothèque ajoutée : une puce « Nom : détails » dans « Sources et licences » du README, que lit « À propos ».
- Aucun `signingConfig` dans Gradle : la CI injecte la signature.
- `.github/workflows/build.yml` n'est jamais renommé : son `run_number` est le `versionCode`.
- Publier = changer `VERSION` et ajouter la section `## X.Y.Z` dans `CHANGELOG.md`, écrite pour l'utilisateur.

## Délégation

- Collecte : délègue le texte des pages web et les recherches simples à haiku-collecte, les extraits de code et les recherches croisées à sonnet-recherche ; Explore seulement pour situer vite un fichier. En parallèle quand les tâches sont indépendantes. Pour un détail ponctuel (lire un fichier déjà repéré), fais-le toi-même : déléguer coûterait plus cher.
- Réfléchir, résumer, interpréter, comparer, décider ou écrire du code : tu le gardes, sur Opus (en mode orchestrateur, l'écriture va à des sous-agents Opus que tu relis, avec la collecte déjà faite dans leur brief).
- Ce qu'ils renvoient est un matériau brut, jamais la réponse finale : vérifie toi-même les chiffres importants.
- En cas de doute, tu gardes la tâche.
- Les agents de .claude/agents/ ne sont chargés qu'au démarrage d'une session : s'ils viennent d'être créés, passe par general-purpose avec leur modèle et leur consigne.

## graphify

This project has a knowledge graph at graphify-out/ with god nodes, community structure, and cross-file relationships.

Rules:
- When graphify-out/graph.json exists, use the graph before your first grep, search or source-file read for a codebase question, and put this rule in every subagent prompt that explores code. For a precise structural lookup, run a terse `file:line` command — `graphify def NAME`, `graphify callers NAME` / `graphify callees NAME` (add `--depth 3` for callers of callers), `graphify chain FROM TO`, `graphify importers FILE`, `graphify tests NAME`, or `graphify outline FILE`; `callers` already cross-checks with rg, so do not grep again to confirm. Use `graphify query "<question>"` for a broad question about how a feature spans files. Read raw files only for the lines these commands point to. Use `graphify path "<A>" "<B>"` for relationships and `graphify explain "<concept>"` for focused concepts. When the answer is under a Markdown heading, `graphify section "<heading>"` prints that section's text, so the .md need not be opened. These return a scoped subgraph, usually much smaller than GRAPH_REPORT.md or raw grep output.
- If graphify-out/wiki/index.md exists, use it for broad navigation instead of raw source browsing.
- Read graphify-out/GRAPH_REPORT.md only for broad architecture review or when query/path/explain do not surface enough context.
- Si la commande graphify manque : `pip install graphifyy`.
- After modifying code, run `graphify update .` to keep the graph current (AST-only, no API cost).
- A committed graphify-out/graph.json is rewritten whole on every build, so a large diff to it in a pull request is expected. Do not flag it as churn or suggest skipping the graph rebuild or its hooks.
