# Graph Report - Astre  (2026-12-27)

## Corpus Check
- 134 files · ~144,141 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 49 file(s) not represented in the graph (top: .xml 29, .csv 7, .properties 3)
- WARNING: 49 of 197 files seen (25%) have no supported extractor and are missing from this graph entirely. It may look complete while representing only part of the codebase.

## Summary
- 2338 nodes · 7742 edges · 138 communities (73 shown, 65 thin omitted)
- Extraction: 92% EXTRACTED · 8% INFERRED · 0% AMBIGUOUS · INFERRED: 648 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `37c4ee79`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- SettingsScreen.kt
- Pilot
- TargetScreenTest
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
- Spot
- TargetSheet.kt
- RedNight.kt
- Settings.kt
- .`les nouveaux gestes n'allouent rien`
- .onCreate
- Course
- Place
- Download.kt
- SkyState
- Orbit
- SkyContent
- .`levers, culminations et couchers conformes a JPL Horizons`
- Target
- sin
- WelcomePages
- SettingsScreenTest.kt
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
- Welcome.kt
- SolarBody
- TonightPage
- TextsTest
- SkyMesh
- TargetTest
- TonightWords.kt
- AlertsTest
- NightEvent
- Kindle.kt
- SkyPainter.kt
- Trouble
- CameraTrouble
- drawLine
- IssPass
- Received
- Ephemeris.kt
- Catalog
- Release.kt
- FriezeContrastTest.kt
- Compass
- Tonight
- MissingPlaceArt
- issCourse
- drawNight
- WidgetScreenTest.kt
- course
- SkyScreenTest
- AboutScreen
- ClockFace
- SkyMeshTest
- Source.kt
- SkyScreen
- Updater.kt
- Flight.kt
- Theme.kt
- UpdateTest.kt
- Labels
- UpdatePanel
- Speed
- Clouds
- MotionTest
- Cover
- Sgp4Test
- CameraScreenTest
- bestSighting
- Shower
- .of
- SkySearch
- Locator.kt
- Rolling
- BeadRow
- sky/Portrait.kt
- Link
- .page
- Online.kt
- StarColor.kt

## God Nodes (most connected - your core abstractions)
1. `SkyState` - 136 edges
2. `Sky` - 86 edges
3. `Place` - 79 edges
4. `Target` - 70 edges
5. `SkyScreen()` - 56 edges
6. `PortraitPainter` - 53 edges
7. `Viewpoint` - 51 edges
8. `SkyPainter` - 50 edges
9. `SkyContent()` - 49 edges
10. `Catalog` - 45 edges

## Surprising Connections (you probably didn't know these)
- `Architecture` --references--> `Glide`  [INFERRED]
  CLAUDE.md → app/src/main/kotlin/com/karelisio/astre/sky/Glide.kt
- `Architecture` --references--> `Cycle`  [INFERRED]
  CLAUDE.md → app/src/main/kotlin/com/karelisio/astre/sky/Glide.kt
- `Architecture` --references--> `Lens`  [INFERRED]
  CLAUDE.md → app/src/main/kotlin/com/karelisio/astre/sky/Lens.kt
- `Architecture` --references--> `Immersion`  [INFERRED]
  CLAUDE.md → app/src/main/kotlin/com/karelisio/astre/sky/Lens.kt
- `Architecture` --references--> `SkyMesh`  [INFERRED]
  CLAUDE.md → app/src/main/kotlin/com/karelisio/astre/sky/SkyMesh.kt

## Import Cycles
- None detected.

## Communities (138 total, 65 thin omitted)

### Community 1 - "Pilot"
Cohesion: 0.06
Nodes (15): turn(), Immersion, Lens, OrientationFilter, Pilot, multiply(), slerp(), turnBefore() (+7 more)

### Community 3 - "on"
Cohesion: 0.08
Nodes (23): secrets, uses, with, jobs, android, name, on, pull_request (+15 more)

### Community 4 - "Events.kt"
Cohesion: 0.11
Nodes (3): isUp(), position(), sunCrossing()

### Community 5 - "SkyInteractionTest"
Cohesion: 0.21
Nodes (3): CameraChoice, AstreTheme(), SkyInteractionTest

### Community 7 - "SettingsScreenTest.kt"
Cohesion: 0.24
Nodes (6): Variant, DARK, LARGE, LIGHT, RED, SettingsScreenTest

### Community 8 - "Astre"
Cohesion: 0.22
Nodes (8): Astre, Build local, Choix simples, Les 4 secrets de signature, Première installation, Sources et licences, Sur un Honor ou un Huawei, Étapes manuelles

### Community 9 - "Viewpoint"
Cohesion: 0.21
Nodes (3): shade(), SkyPainter, Viewpoint

### Community 11 - "Nouveautés d'Astre"
Cohesion: 0.33
Nodes (5): 0.1.0, 0.2.0, 0.3.0, 0.4.0, Nouveautés d'Astre

### Community 15 - "build_assets.py"
Cohesion: 0.10
Nodes (16): build_cities(), build_constellations(), build_globes(), build_milky_way(), build_stars(), designation(), distance(), fill() (+8 more)

### Community 16 - "TimeArc"
Cohesion: 0.26
Nodes (4): TimeArc, drawNight(), nightBand(), skyTint()

### Community 17 - "SkyInteractionTest.kt"
Cohesion: 0.07
Nodes (4): refusesForGood(), rememberAccesses(), feel(), feelToggle()

### Community 19 - "SkyScreen.kt"
Cohesion: 0.06
Nodes (4): appSettings(), ownUri(), show(), covers()

### Community 20 - "Alerts.kt"
Cohesion: 0.14
Nodes (9): AlertReceiver, isHandled(), nextAlert(), RefreshWorker, Verdict, verdict(), CLOUDY, OVER (+1 more)

### Community 21 - "UpdateTest"
Cohesion: 0.30
Nodes (3): receive(), UpdateTest, Reply

### Community 22 - "Frieze.kt"
Cohesion: 0.09
Nodes (3): CalibrationCard(), eight(), lensOf()

### Community 23 - "Target"
Cohesion: 0.12
Nodes (11): PortraitPainter, portraitShare(), Portrait(), rememberPortraitPainter(), StarSize(), eventArt(), moonArt(), night() (+3 more)

### Community 24 - "TonightWidget.kt"
Cohesion: 0.08
Nodes (4): previewWidget(), sampleNight(), TonightReceiver, TonightWidget

### Community 25 - "Showers.kt"
Cohesion: 0.15
Nodes (16): Night, NightKind, MIDNIGHT_SUN, NORMAL, POLAR_NIGHT, MoonGlare, NONE, SLIGHT (+8 more)

### Community 26 - "Spot"
Cohesion: 0.12
Nodes (16): Spot, coordinates(), Locating, FAILED, IDLE, REFUSED, SEARCHING, LocatingMessage() (+8 more)

### Community 28 - "RedNight.kt"
Cohesion: 0.17
Nodes (3): NightTheme(), reddened(), RedNightBars()

### Community 29 - "Settings.kt"
Cohesion: 0.09
Nodes (8): Layer, CARDINALS, LAND, LINES, MILKY_WAY, NAMES, STATION, layerSketch()

### Community 31 - ".`les nouveaux gestes n'allouent rien`"
Cohesion: 0.10
Nodes (11): Cycle, Glide, shortened(), traceSeconds(), Focus, Tracing, Approach, GuideSight() (+3 more)

### Community 33 - "Course"
Cohesion: 0.22
Nodes (8): Course, vivid(), vividColor(), CurveCursor, CurveScale, drawCourse(), HeightCurve(), Night()

### Community 34 - "Place"
Cohesion: 0.26
Nodes (4): Place, Cities, City, CitiesTest

### Community 35 - "Download.kt"
Cohesion: 0.12
Nodes (5): Damaged, follow(), receiveRest(), isOnGitHub(), HttpURLConnection

### Community 36 - "SkyState"
Cohesion: 0.13
Nodes (5): Bearing, lockAngle(), SkyState, draw(), Moment()

### Community 37 - "Orbit"
Cohesion: 0.13
Nodes (15): Standing, standing(), GONE, HIDDEN, NEVER, RISES, TOO_BRIGHT, VISIBLE (+7 more)

### Community 38 - "SkyContent"
Cohesion: 0.17
Nodes (17): FrameRate, Appearing(), bottomShade(), DateDialog(), FollowButton(), Frames(), Header(), Overlay() (+9 more)

### Community 39 - ".`levers, culminations et couchers conformes a JPL Horizons`"
Cohesion: 0.27
Nodes (8): body(), reference(), utc(), Worst, rad(), separation(), SkyTest, turn()

### Community 41 - "Target"
Cohesion: 0.15
Nodes (25): eveningMonth(), isIn(), lightAge(), lightYears(), magnitude(), magnitudeText(), rounded(), solarDistance() (+17 more)

### Community 43 - "WelcomePages"
Cohesion: 0.22
Nodes (12): Accesses, cutsBackground(), Actions(), appearing(), DipperProgress(), FillingSky(), halo(), isSettled() (+4 more)

### Community 45 - "star"
Cohesion: 0.35
Nodes (4): night(), EventsTest, minutes(), star()

### Community 47 - "Access"
Cohesion: 0.19
Nodes (8): Access, BATTERY, CAMERA, EXACT, INSTALL, NOTIFICATIONS, PLACE, UpdateSheet()

### Community 48 - "MoonPhase"
Cohesion: 0.14
Nodes (11): MoonPhase, moonPhase(), FIRST_QUARTER, FULL, LAST_QUARTER, NEW, WANING_CRESCENT, WANING_GIBBOUS (+3 more)

### Community 49 - "tonight"
Cohesion: 0.18
Nodes (18): bests(), moonEvents(), NightEvent, Best, Meteors, MoonRise, MoonSet, Station (+10 more)

### Community 50 - "Online"
Cohesion: 0.27
Nodes (6): Alerts, cloudsUrl(), Online, refreshWidgets(), widgetNight(), Architecture

### Community 52 - "SearchPanel"
Cohesion: 0.27
Nodes (11): brandPolygon(), brandStar(), Answer, find(), Found, NothingFound(), SearchPanel(), SearchSheet() (+3 more)

### Community 53 - "Astre"
Cohesion: 0.33
Nodes (5): Astre, Commandes, Délégation, graphify, Standards

### Community 56 - "SolarBody"
Cohesion: 0.17
Nodes (11): SolarBody, JUPITER, MARS, MERCURY, MOON, NEPTUNE, SATURN, SUN (+3 more)

### Community 57 - "TonightPage"
Cohesion: 0.17
Nodes (19): AlertChoice, Alerts(), cloudBanks(), Header(), Notice(), PageRow(), PassRow(), portholeColor() (+11 more)

### Community 58 - "TextsTest"
Cohesion: 0.21
Nodes (6): Block, Mark, BULLET, TEXT, TITLE, TextsTest

### Community 59 - "SkyMesh"
Cohesion: 0.20
Nodes (3): SkyMesh, Streaks, Wave

### Community 60 - "TargetTest"
Cohesion: 0.19
Nodes (4): Sky, starKind(), ArcMoon, TargetTest

### Community 61 - "TonightWords.kt"
Cohesion: 0.21
Nodes (17): cardinal(), describeDirection(), heading(), path(), local(), Meteors(), dates(), details() (+9 more)

### Community 63 - "NightEvent"
Cohesion: 0.12
Nodes (19): isOver(), bandArt(), picture(), bandHeight(), BandScale, beads(), beadWidth(), coming() (+11 more)

### Community 64 - "Kindle.kt"
Cohesion: 0.09
Nodes (6): Halos, haloPaint(), StationPortrait, eased(), kindle(), Spark

### Community 67 - "Trouble"
Cohesion: 0.11
Nodes (17): dropSessions(), install(), Trouble, BLOCKED, CANCELLED, DAMAGED, FOREIGN, INCOMPATIBLE (+9 more)

### Community 68 - "CameraTrouble"
Cohesion: 0.21
Nodes (10): AlignHint(), CameraLayer(), CameraPanel(), CameraTrouble, BLOCKED, BUSY, MISSING, REFUSED (+2 more)

### Community 69 - "drawLine"
Cohesion: 0.22
Nodes (15): alarmClock(), arrival(), battery(), bell(), gilded(), halo(), Stars, tint() (+7 more)

### Community 70 - "IssPass"
Cohesion: 0.17
Nodes (7): announce(), passPicture(), IssPass, PassSight, drawDome(), Trail, durationText()

### Community 73 - "Catalog"
Cohesion: 0.07
Nodes (16): Catalog, Constellation, highlights(), blackbodyColor(), starTemperature(), kind(), name(), vectors() (+8 more)

### Community 75 - "Release.kt"
Cohesion: 0.13
Nodes (11): Answer, ERROR, FOUND, OFFLINE, TOO_SOON, UP_TO_DATE, Apk, parseRelease() (+3 more)

### Community 78 - "Tonight"
Cohesion: 0.39
Nodes (16): Tonight, fitting(), BandArt(), Label(), Line(), Moon(), MoonArt(), Night() (+8 more)

### Community 79 - "MissingPlaceArt"
Cohesion: 0.33
Nodes (4): MissingPlaceArt(), nightStars(), cookie(), placeArt()

### Community 80 - "issCourse"
Cohesion: 0.23
Nodes (6): issCourse(), Glimpse, passes(), PassFinder, PassPoint, IssTest

### Community 81 - "drawNight"
Cohesion: 0.14
Nodes (11): ArcCursor, ArcInks, ArcShape, arcTint(), asHour(), drawNight(), drawStation(), moonPath() (+3 more)

### Community 83 - "course"
Cohesion: 0.24
Nodes (4): altitudes(), course(), latitudeToSee(), IssScreenTest

### Community 85 - "AboutScreen"
Cohesion: 0.60
Nodes (4): AboutScreen(), CloseButton(), Fold(), Page()

### Community 87 - "SkyMeshTest"
Cohesion: 0.22
Nodes (4): faintestMagnitude(), Relief, Plane, SkyMeshTest

### Community 107 - "SkyScreen"
Cohesion: 0.11
Nodes (19): Feel, CALM, LIVELY, NORMAL, Settings, SettingsStore, CameraImage(), Door() (+11 more)

### Community 108 - "Updater.kt"
Cohesion: 0.11
Nodes (9): troubleOf(), Stage, Confirming, Downloading, Failed, Installing, Locked, Offered (+1 more)

### Community 109 - "Flight.kt"
Cohesion: 0.18
Nodes (6): Flight, FlightLayer(), flightPath(), smooth(), CardScaffold(), overHandle()

### Community 113 - "UpdatePanel"
Cohesion: 0.32
Nodes (8): AccessArt(), GrantedMark(), ConfirmInstall(), NewsPanel(), NewsSheet(), Progress(), Received(), UpdatePanel()

### Community 114 - "Speed"
Cohesion: 0.40
Nodes (4): Speed, HOUR, MINUTE, MINUTES

### Community 115 - "Clouds"
Cohesion: 0.21
Nodes (5): Clouds, Bead, drawVeil(), Frieze(), NightScale

### Community 118 - "Cover"
Cohesion: 0.40
Nodes (5): Cover, ABOUT, ACCESSES, SETTINGS, TONIGHT

### Community 126 - "bestSighting"
Cohesion: 0.19
Nodes (10): bestSighting(), darkEnough(), ofDate(), Passage, passage(), PassageKind, ALWAYS_UP, NEVER_UP (+2 more)

### Community 127 - "Shower"
Cohesion: 0.15
Nodes (13): Shower, DELTA_AQUARIIDS, DRACONIDS, ETA_AQUARIIDS, GEMINIDS, LEONIDS, LYRIDS, NORTHERN_TAURIDS (+5 more)

### Community 129 - "SkySearch"
Cohesion: 0.33
Nodes (5): fold(), foldStar(), SkySearch, Entry, SkySearchTest

### Community 131 - "Rolling"
Cohesion: 0.25
Nodes (4): cascade(), Rolling(), swap(), tappable()

### Community 132 - "BeadRow"
Cohesion: 0.42
Nodes (7): BeadRow(), MeteorArt(), PassDome(), Pearl(), StarMark(), SunMark(), nightColor()

### Community 133 - "sky/Portrait.kt"
Cohesion: 0.31
Nodes (4): match(), typos(), CloudLook, strip()

### Community 134 - "Link"
Cohesion: 0.31
Nodes (6): intent(), Link, Place, Tonight, Visit, takeLink()

## Knowledge Gaps
- **119 isolated node(s):** `PLACE`, `NOTIFICATIONS`, `CAMERA`, `EXACT`, `BATTERY` (+114 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 487 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **65 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `SkyState` connect `SkyState` to `SettingsScreen.kt`, `Pilot`, `TargetScreenTest`, `SkyInteractionTest`, `SettingsScreenTest.kt`, `Viewpoint`, `TimeArc`, `SkyInteractionTest.kt`, `PlaceSheet.kt`, `SkyScreen.kt`, `Target`, `TonightWidget.kt`, `TargetSheet.kt`, `.`les nouveaux gestes n'allouent rien``, `.onCreate`, `Course`, `Orbit`, `SkyContent`, `Target`, `sin`, `SettingsScreenTest.kt`, `Online`, `SkyStateTest`, `SearchPanel`, `TimeArc`, `TonightPage`, `TonightWords.kt`, `drawLine`, `IssPass`, `Ephemeris.kt`, `Catalog`, `Guide.kt`, `drawNight`, `course`, `SkyScreenTest`, `ClockFace`, `SkyScreen`, `Flight.kt`, `Clouds`, `MotionTest`, `CameraScreenTest`, `BeadRow`, `.page`?**
  _High betweenness centrality (0.143) - this node is a cross-community bridge._
- **Are the 9 inferred relationships involving `SkyState` (e.g. with `Bearing` and `Ephemeris`) actually correct?**
  _`SkyState` has 9 INFERRED edges - model-reasoned connections that need verification._
- **What connects `PLACE`, `NOTIFICATIONS`, `CAMERA` to the rest of the system?**
  _119 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `SettingsScreen.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.06554019457245264 - nodes in this community are weakly interconnected._
- **Why does `Place` connect `Place` to `SettingsScreen.kt`, `TargetScreenTest`, `Events.kt`, `Viewpoint`, `TimeArc`, `PlaceSheet.kt`, `TonightWidget.kt`, `Showers.kt`, `Spot`, `Settings.kt`, `SkyState`, `.`levers, culminations et couchers conformes a JPL Horizons``, `sin`, `SettingsScreenTest.kt`, `star`, `Online.kt`, `MoonPhase`, `tonight`, `Online`, `SkyStateTest`, `TimeArc`, `TextsTest`, `NightEvent`, `SkyPainter.kt`, `instant`, `drawLine`, `IssPass`, `Ephemeris.kt`, `Compass`, `issCourse`, `WidgetScreenTest.kt`, `course`, `SkyScreenTest`, `SkyMeshTest`, `SkyScreen`, `bestSighting`, `.of`, `Locator.kt`, `.page`, `Online.kt`?**
  _High betweenness centrality (0.061) - this node is a cross-community bridge._
- **Are the 19 inferred relationships involving `Sky` (e.g. with `watch()` and `Glimpse`) actually correct?**
  _`Sky` has 19 INFERRED edges - model-reasoned connections that need verification._
- **Should `Pilot` be split into smaller, more focused modules?**
  _Cohesion score 0.05700852189244784 - nodes in this community are weakly interconnected._