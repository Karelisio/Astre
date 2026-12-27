# Graph Report - Astre  (2026-12-27)

## Corpus Check
- 127 files · ~133,317 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 48 file(s) not represented in the graph (top: .xml 28, .csv 7, .properties 3)
- WARNING: 48 of 189 files seen (25%) have no supported extractor and are missing from this graph entirely. It may look complete while representing only part of the codebase.

## Summary
- 2189 nodes · 7205 edges · 125 communities (69 shown, 56 thin omitted)
- Extraction: 92% EXTRACTED · 8% INFERRED · 0% AMBIGUOUS · INFERRED: 584 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `2be38124`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- Pilot
- SkyContent
- on
- Events.kt
- SkyInteractionTest
- Type.kt
- SettingsScreenTest.kt
- Astre
- Viewpoint
- Nouveautés d'Astre
- SourcesTask
- build_assets.py
- TimeArc
- SkyInteractionTest.kt
- SkyScreen.kt
- Alerts.kt
- UpdateTest
- Frieze.kt
- Target
- TonightWidget.kt
- Showers.kt
- PlacePanelTest.kt
- RedNight.kt
- SkyAssets
- MainActivity.kt
- Course
- turnBefore
- Download.kt
- SkyState
- IssPass
- SkyContent
- .`levers, culminations et couchers conformes a JPL Horizons`
- Target
- WelcomePages
- Atmosphere
- star
- Online.kt
- Access
- MoonPhase
- tonight
- Online
- SkyStateTest
- SearchPanel
- Astre
- TimeArc
- TargetSheet.kt
- SolarBody
- Clouds
- TextsTest
- SkyMesh
- TargetTest
- TonightWords.kt
- AlertsTest
- NightEvent
- StationPortrait
- SkyPainter.kt
- Trouble
- CameraTrouble
- drawLine
- SettingsScreen
- Received
- Ephemeris.kt
- Catalog
- Lens
- Release
- FriezeContrastTest.kt
- Compass
- Tonight
- Art.kt
- Install.kt
- ArcShape
- WidgetScreenTest.kt
- course
- Layer
- AboutScreen
- TimeArcPanel
- Sky
- SkyScreen
- Updater.kt
- BearingTest
- Theme.kt
- nextShowers
- Labels
- UpdatePanel
- Speed
- Verdict
- Answer
- Cover
- Sgp4Test

## God Nodes (most connected - your core abstractions)
1. `SkyState` - 123 edges
2. `Sky` - 82 edges
3. `Place` - 79 edges
4. `Target` - 67 edges
5. `SkyScreen()` - 55 edges
6. `PortraitPainter` - 51 edges
7. `SkyContent()` - 48 edges
8. `Catalog` - 45 edges
9. `SettingsStore` - 42 edges
10. `Viewpoint` - 42 edges

## Surprising Connections (you probably didn't know these)
- `Standards` --references--> `SkyMeshTest`  [INFERRED]
  CLAUDE.md → app/src/test/kotlin/com/karelisio/astre/sky/SkyMeshTest.kt
- `Architecture` --references--> `Pilot`  [INFERRED]
  CLAUDE.md → app/src/main/kotlin/com/karelisio/astre/sky/Pilot.kt
- `Architecture` --references--> `SettingsStore`  [INFERRED]
  CLAUDE.md → app/src/main/kotlin/com/karelisio/astre/data/Settings.kt
- `Architecture` --references--> `Updater`  [INFERRED]
  CLAUDE.md → app/src/main/kotlin/com/karelisio/astre/update/Updater.kt
- `Architecture` --references--> `PortraitPainter`  [INFERRED]
  CLAUDE.md → app/src/main/kotlin/com/karelisio/astre/sky/Portrait.kt

## Import Cycles
- None detected.

## Communities (125 total, 56 thin omitted)

### Community 1 - "Pilot"
Cohesion: 0.18
Nodes (3): turn(), Pilot, multiply()

### Community 2 - "SkyContent"
Cohesion: 0.07
Nodes (11): CameraScreenTest, CaptureTest, Variant, DARK, LARGE, LIGHT, RED, IconTest (+3 more)

### Community 3 - "on"
Cohesion: 0.08
Nodes (23): secrets, uses, with, jobs, android, name, on, pull_request (+15 more)

### Community 4 - "Events.kt"
Cohesion: 0.13
Nodes (12): bestSighting(), isUp(), ofDate(), Passage, passage(), PassageKind, ALWAYS_UP, NEVER_UP (+4 more)

### Community 5 - "SkyInteractionTest"
Cohesion: 0.27
Nodes (3): CameraChoice, AstreTheme(), SkyInteractionTest

### Community 8 - "Astre"
Cohesion: 0.22
Nodes (8): Astre, Build local, Choix simples, Les 4 secrets de signature, Première installation, Sources et licences, Sur un Honor ou un Huawei, Étapes manuelles

### Community 9 - "Viewpoint"
Cohesion: 0.17
Nodes (6): haloPaint(), markBody(), shade(), SkyPainter, Trail, Viewpoint

### Community 11 - "Nouveautés d'Astre"
Cohesion: 0.33
Nodes (5): 0.1.0, 0.2.0, 0.3.0, 0.4.0, Nouveautés d'Astre

### Community 15 - "build_assets.py"
Cohesion: 0.10
Nodes (16): build_cities(), build_constellations(), build_globes(), build_milky_way(), build_stars(), designation(), distance(), fill() (+8 more)

### Community 16 - "TimeArc"
Cohesion: 0.15
Nodes (9): TimeArc, drawNight(), nightBand(), skyTint(), ArcInks, arcTint(), drawNight(), drawStation() (+1 more)

### Community 19 - "SkyScreen.kt"
Cohesion: 0.05
Nodes (3): appSettings(), ownUri(), cloudBanks()

### Community 20 - "Alerts.kt"
Cohesion: 0.17
Nodes (5): AlertReceiver, isHandled(), nextAlert(), RefreshWorker, Settings

### Community 21 - "UpdateTest"
Cohesion: 0.16
Nodes (4): isOnGitHub(), UpdateTest, InputStream, Reply

### Community 22 - "Frieze.kt"
Cohesion: 0.07
Nodes (4): CalibrationCard(), eight(), lensOf(), MissingPlaceArt()

### Community 23 - "Target"
Cohesion: 0.17
Nodes (6): PortraitPainter, StarMark(), brandStar(), Portrait(), rememberPortraitPainter(), Header()

### Community 24 - "TonightWidget.kt"
Cohesion: 0.08
Nodes (4): previewWidget(), refreshWidgets(), TonightReceiver, TonightWidget

### Community 25 - "Showers.kt"
Cohesion: 0.08
Nodes (29): darkEnough(), Night, NightKind, MIDNIGHT_SUN, NORMAL, POLAR_NIGHT, MoonGlare, NONE (+21 more)

### Community 26 - "PlacePanelTest.kt"
Cohesion: 0.05
Nodes (31): Place, Cities, City, fold(), match(), typos(), current(), locate() (+23 more)

### Community 28 - "RedNight.kt"
Cohesion: 0.15
Nodes (3): NightTheme(), reddened(), RedNightBars()

### Community 31 - "SkyAssets"
Cohesion: 0.24
Nodes (3): name(), SkyAssets, sampleNight()

### Community 33 - "Course"
Cohesion: 0.27
Nodes (5): Course, CurveCursor, CurveScale, drawCourse(), HeightCurve()

### Community 34 - "turnBefore"
Cohesion: 0.20
Nodes (4): OrientationFilter, slerp(), turnBefore(), OrientationFilterTest

### Community 35 - "Download.kt"
Cohesion: 0.13
Nodes (5): Damaged, follow(), receive(), receiveRest(), HttpURLConnection

### Community 36 - "SkyState"
Cohesion: 0.11
Nodes (7): Bearing, lockAngle(), SkyState, draw(), GuideSight(), TimeArea(), Architecture

### Community 37 - "IssPass"
Cohesion: 0.05
Nodes (40): announce(), passPicture(), issCourse(), Standing, standing(), GONE, HIDDEN, NEVER (+32 more)

### Community 38 - "SkyContent"
Cohesion: 0.19
Nodes (16): Appearing(), bottomShade(), CardScaffold(), Covered, covers(), FollowButton(), overHandle(), Overlay() (+8 more)

### Community 39 - ".`levers, culminations et couchers conformes a JPL Horizons`"
Cohesion: 0.21
Nodes (9): IssTest, body(), reference(), utc(), Worst, rad(), separation(), SkyTest (+1 more)

### Community 41 - "Target"
Cohesion: 0.13
Nodes (33): highlights(), eveningMonth(), isIn(), lightAge(), lightYears(), magnitude(), magnitudeText(), rounded() (+25 more)

### Community 43 - "WelcomePages"
Cohesion: 0.22
Nodes (12): Accesses, cutsBackground(), Actions(), appearing(), DipperProgress(), FillingSky(), halo(), isSettled() (+4 more)

### Community 44 - "Atmosphere"
Cohesion: 0.25
Nodes (3): Atmosphere, interpolate(), AtmosphereTest

### Community 45 - "star"
Cohesion: 0.35
Nodes (4): night(), EventsTest, minutes(), star()

### Community 46 - "Online.kt"
Cohesion: 0.13
Nodes (5): parseClouds(), parseOrbit(), download(), Refused, OnlineTest

### Community 47 - "Access"
Cohesion: 0.15
Nodes (10): Access, BATTERY, CAMERA, EXACT, INSTALL, NOTIFICATIONS, PLACE, rememberAccesses() (+2 more)

### Community 48 - "MoonPhase"
Cohesion: 0.17
Nodes (11): MoonPhase, moonPhase(), FIRST_QUARTER, FULL, LAST_QUARTER, NEW, WANING_CRESCENT, WANING_GIBBOUS (+3 more)

### Community 49 - "tonight"
Cohesion: 0.18
Nodes (18): bests(), moonEvents(), NightEvent, Best, Meteors, MoonRise, MoonSet, Station (+10 more)

### Community 50 - "Online"
Cohesion: 0.34
Nodes (4): Alerts, cloudsUrl(), Online, widgetNight()

### Community 52 - "SearchPanel"
Cohesion: 0.24
Nodes (9): Answer, find(), Found, NothingFound(), SearchPanel(), SearchSheet(), suggest(), SuggestionGrid() (+1 more)

### Community 53 - "Astre"
Cohesion: 0.33
Nodes (5): Astre, Commandes, Délégation, graphify, Standards

### Community 56 - "SolarBody"
Cohesion: 0.09
Nodes (10): SolarBody, JUPITER, MARS, MERCURY, MOON, NEPTUNE, SATURN, SUN (+2 more)

### Community 57 - "Clouds"
Cohesion: 0.09
Nodes (26): Clouds, Bead, BeadRow(), drawVeil(), Frieze(), MeteorArt(), NightScale, PassDome() (+18 more)

### Community 58 - "TextsTest"
Cohesion: 0.16
Nodes (7): FrameRate, Block, Mark, BULLET, TEXT, TITLE, TextsTest

### Community 59 - "SkyMesh"
Cohesion: 0.23
Nodes (4): Relief, Plane, SkyMesh, touchScore()

### Community 60 - "TargetTest"
Cohesion: 0.23
Nodes (3): latitudeToSee(), starKind(), TargetTest

### Community 61 - "TonightWords.kt"
Cohesion: 0.26
Nodes (13): dates(), details(), eveningOf(), halfHour(), headline(), home(), nightDates(), reign() (+5 more)

### Community 63 - "NightEvent"
Cohesion: 0.14
Nodes (18): isOver(), bandArt(), bandHeight(), BandScale, beads(), beadWidth(), coming(), Layout (+10 more)

### Community 65 - "SkyPainter.kt"
Cohesion: 0.16
Nodes (3): CloudLook, strip(), textPaint()

### Community 67 - "Trouble"
Cohesion: 0.14
Nodes (13): Trouble, BLOCKED, CANCELLED, DAMAGED, FOREIGN, INCOMPATIBLE, OFFLINE, OLDER (+5 more)

### Community 68 - "CameraTrouble"
Cohesion: 0.19
Nodes (9): CameraLayer(), CameraPanel(), CameraTrouble, BLOCKED, BUSY, MISSING, REFUSED, ShutArt() (+1 more)

### Community 69 - "drawLine"
Cohesion: 0.20
Nodes (18): AccessArt(), alarmClock(), arrival(), battery(), bell(), gilded(), GrantedMark(), halo() (+10 more)

### Community 70 - "SettingsScreen"
Cohesion: 0.33
Nodes (10): Door(), LayerTile(), sample(), SettingsDoors, SettingsScreen(), SkySample(), UpdateChoice, UpdateRow() (+2 more)

### Community 73 - "Catalog"
Cohesion: 0.10
Nodes (11): Catalog, Constellation, blackbodyColor(), bolometricCorrection(), starRadius(), starTemperature(), kind(), vectors() (+3 more)

### Community 74 - "Lens"
Cohesion: 0.24
Nodes (4): Immersion, Lens, lens(), LensTest

### Community 75 - "Release"
Cohesion: 0.27
Nodes (5): Apk, parseRelease(), Release, Releases, Version

### Community 78 - "Tonight"
Cohesion: 0.38
Nodes (15): Tonight, fitting(), BandArt(), Label(), Line(), Moon(), MoonArt(), Night() (+7 more)

### Community 79 - "Art.kt"
Cohesion: 0.23
Nodes (10): portraitShare(), nightStars(), cookie(), eventArt(), moonArt(), night(), pearl(), picture() (+2 more)

### Community 80 - "Install.kt"
Cohesion: 0.33
Nodes (4): dropSessions(), install(), UpdateReceiver, vet()

### Community 81 - "ArcShape"
Cohesion: 0.24
Nodes (3): ArcCursor, brandPolygon(), ArcShape

### Community 83 - "course"
Cohesion: 0.31
Nodes (3): altitudes(), course(), IssScreenTest

### Community 84 - "Layer"
Cohesion: 0.22
Nodes (8): Layer, CARDINALS, LAND, LINES, MILKY_WAY, NAMES, STATION, layerSketch()

### Community 85 - "AboutScreen"
Cohesion: 0.33
Nodes (6): AboutScreen(), CloseButton(), Credit, Fold(), Page(), sources()

### Community 86 - "TimeArcPanel"
Cohesion: 0.23
Nodes (9): ClockFace, DateDialog(), Header(), asHour(), hourOf(), local(), PlayButton(), TimeArcPanel() (+1 more)

### Community 87 - "Sky"
Cohesion: 0.17
Nodes (7): Sky, ArcMoon, faintestMagnitude(), SkyMeshTest, direction(), project(), ViewpointTest

### Community 107 - "SkyScreen"
Cohesion: 0.09
Nodes (10): Feel, CALM, LIVELY, NORMAL, SettingsStore, CameraImage(), SkyScreen(), ConfirmInstall() (+2 more)

### Community 108 - "Updater.kt"
Cohesion: 0.13
Nodes (8): troubleOf(), Stage, Confirming, Downloading, Failed, Installing, Locked, Offered

### Community 113 - "UpdatePanel"
Cohesion: 0.57
Nodes (5): NewsPanel(), NewsSheet(), Progress(), Received(), UpdatePanel()

### Community 114 - "Speed"
Cohesion: 0.40
Nodes (4): Speed, HOUR, MINUTE, MINUTES

### Community 115 - "Verdict"
Cohesion: 0.33
Nodes (5): Verdict, verdict(), CLOUDY, OVER, SEND

### Community 117 - "Answer"
Cohesion: 0.33
Nodes (6): Answer, ERROR, FOUND, OFFLINE, TOO_SOON, UP_TO_DATE

### Community 118 - "Cover"
Cohesion: 0.40
Nodes (5): Cover, ABOUT, ACCESSES, SETTINGS, TONIGHT

## Knowledge Gaps
- **119 isolated node(s):** `Figure`, `Star`, `Downloading`, `Installing`, `Locked` (+114 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 469 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **56 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `SkyState` connect `SkyState` to `TargetSheet.kt`, `Pilot`, `SkyContent`, `SkyInteractionTest`, `SettingsScreenTest.kt`, `Viewpoint`, `TimeArc`, `SkyInteractionTest.kt`, `PlaceSheet.kt`, `SkyScreen.kt`, `Target`, `TonightWidget.kt`, `SettingsScreen.kt`, `SkyAssets`, `MainActivity.kt`, `Course`, `IssPass`, `SkyContent`, `Target`, `sin`, `Online`, `SkyStateTest`, `SearchPanel`, `TimeArc`, `TargetSheet.kt`, `Clouds`, `TextsTest`, `instant`, `drawLine`, `Ephemeris.kt`, `Catalog`, `Lens`, `ArcShape`, `course`, `TimeArcPanel`, `SkyScreen`?**
  _High betweenness centrality (0.099) - this node is a cross-community bridge._
- **Are the 7 inferred relationships involving `SkyState` (e.g. with `Bearing` and `Ephemeris`) actually correct?**
  _`SkyState` has 7 INFERRED edges - model-reasoned connections that need verification._
- **What connects `Figure`, `Star`, `Downloading` to the rest of the system?**
  _119 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `TargetSheet.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.08866995073891626 - nodes in this community are weakly interconnected._
- **Why does `Place` connect `PlacePanelTest.kt` to `SkyContent`, `Events.kt`, `SettingsScreenTest.kt`, `Viewpoint`, `TimeArc`, `PlaceSheet.kt`, `TonightWidget.kt`, `Showers.kt`, `SettingsScreen.kt`, `Settings.kt`, `SkyAssets`, `MainActivity.kt`, `turnBefore`, `SkyState`, `IssPass`, `.`levers, culminations et couchers conformes a JPL Horizons``, `AlertsTest.kt`, `sin`, `star`, `Online.kt`, `MoonPhase`, `tonight`, `Online`, `SkyStateTest`, `SearchPanel`, `TimeArc`, `SolarBody`, `Clouds`, `TextsTest`, `NightEvent`, `SkyPainter.kt`, `instant`, `drawLine`, `Ephemeris.kt`, `Catalog`, `Compass`, `WidgetScreenTest.kt`, `course`, `Sky`, `SkyScreen`, `nextShowers`?**
  _High betweenness centrality (0.075) - this node is a cross-community bridge._
- **Are the 19 inferred relationships involving `Sky` (e.g. with `watch()` and `Glimpse`) actually correct?**
  _`Sky` has 19 INFERRED edges - model-reasoned connections that need verification._
- **Should `SkyContent` be split into smaller, more focused modules?**
  _Cohesion score 0.07382039573820395 - nodes in this community are weakly interconnected._