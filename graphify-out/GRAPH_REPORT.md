# Graph Report - Astre  (2026-12-27)

## Corpus Check
- 134 files · ~146,562 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 49 file(s) not represented in the graph (top: .xml 29, .csv 7, .properties 3)
- WARNING: 49 of 197 files seen (25%) have no supported extractor and are missing from this graph entirely. It may look complete while representing only part of the codebase.

## Summary
- 2359 nodes · 7834 edges · 125 communities (65 shown, 60 thin omitted)
- Extraction: 92% EXTRACTED · 8% INFERRED · 0% AMBIGUOUS · INFERRED: 653 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `8c6461af`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- SettingsScreen.kt
- Pilot
- .captureVariants
- on
- Events.kt
- SkyInteractionTest
- Type.kt
- OrientationFilterTest.kt
- Astre
- Viewpoint
- Nouveautés d'Astre
- SourcesTask
- build_assets.py
- Atmosphere
- SkyInteractionTest.kt
- SkyScreen.kt
- Alerts.kt
- UpdateTest
- Frieze.kt
- Target
- TonightWidget.kt
- Showers.kt
- Place
- BearingTest
- Settings.kt
- .`les nouveaux gestes n'allouent rien`
- MainActivity.kt
- Course
- SkyTest.kt
- Download.kt
- SkyState
- Orbit
- SkyContent
- .`levers, culminations et couchers conformes a JPL Horizons`
- nextShowers
- sin
- WelcomePages
- star
- Online.kt
- Access
- MoonPhase
- tonight
- Online
- Lens
- SearchPanel
- PassageKind
- Relief
- SolarBody
- TonightPage
- TextsTest
- SkyMesh
- TargetTest
- sampleNight
- AlertsTest
- NightEvent
- Kindle.kt
- SkyPainter.kt
- Trouble
- drawLine
- IssPass
- Received
- Ephemeris.kt
- Catalog
- Guide.kt
- Release.kt
- Compass
- Tonight
- MissingPlaceArt
- issCourse
- TimeArc
- WidgetScreenTest.kt
- course
- heading
- Sky
- Source.kt
- SkyScreen
- Updater.kt
- Flight.kt
- Theme.kt
- UpdateTest.kt
- UpdatePanel
- Speed
- Cover
- Sgp4Test
- bestSighting
- Shower
- .of
- BeadRow
- Link
- .page

## God Nodes (most connected - your core abstractions)
1. `SkyState` - 138 edges
2. `Sky` - 86 edges
3. `Place` - 79 edges
4. `Target` - 70 edges
5. `SkyScreen()` - 57 edges
6. `PortraitPainter` - 53 edges
7. `SkyPainter` - 52 edges
8. `Viewpoint` - 52 edges
9. `SkyContent()` - 51 edges
10. `Catalog` - 46 edges

## Surprising Connections (you probably didn't know these)
- `Architecture` --references--> `Glide`  [INFERRED]
  CLAUDE.md → app/src/main/kotlin/com/karelisio/astre/sky/Glide.kt
- `Architecture` --references--> `Cycle`  [INFERRED]
  CLAUDE.md → app/src/main/kotlin/com/karelisio/astre/sky/Glide.kt
- `Architecture` --references--> `Lens`  [INFERRED]
  CLAUDE.md → app/src/main/kotlin/com/karelisio/astre/sky/Lens.kt
- `Architecture` --references--> `Immersion`  [INFERRED]
  CLAUDE.md → app/src/main/kotlin/com/karelisio/astre/sky/Lens.kt
- `Architecture` --references--> `SkyPainter`  [INFERRED]
  CLAUDE.md → app/src/main/kotlin/com/karelisio/astre/sky/SkyPainter.kt

## Import Cycles
- None detected.

## Communities (125 total, 60 thin omitted)

### Community 1 - "Pilot"
Cohesion: 0.11
Nodes (8): turn(), Immersion, Pilot, multiply(), slerp(), turnBefore(), lens(), LensTest

### Community 2 - ".captureVariants"
Cohesion: 0.05
Nodes (14): CameraScreenTest, CaptureTest, Variant, DARK, LARGE, LIGHT, RED, IconTest (+6 more)

### Community 3 - "on"
Cohesion: 0.08
Nodes (23): secrets, uses, with, jobs, android, name, on, pull_request (+15 more)

### Community 4 - "Events.kt"
Cohesion: 0.11
Nodes (3): isUp(), position(), sunCrossing()

### Community 8 - "Astre"
Cohesion: 0.22
Nodes (8): Astre, Build local, Choix simples, Les 4 secrets de signature, Première installation, Sources et licences, Sur un Honor ou un Huawei, Étapes manuelles

### Community 9 - "Viewpoint"
Cohesion: 0.15
Nodes (4): Labels, markBody(), shade(), SkyPainter

### Community 11 - "Nouveautés d'Astre"
Cohesion: 0.29
Nodes (6): 0.1.0, 0.2.0, 0.3.0, 0.4.0, 1.0.0, Nouveautés d'Astre

### Community 15 - "build_assets.py"
Cohesion: 0.10
Nodes (16): build_cities(), build_constellations(), build_globes(), build_milky_way(), build_stars(), designation(), distance(), fill() (+8 more)

### Community 17 - "SkyInteractionTest.kt"
Cohesion: 0.07
Nodes (4): refusesForGood(), rememberAccesses(), feel(), feelToggle()

### Community 19 - "SkyScreen.kt"
Cohesion: 0.06
Nodes (6): appSettings(), ownUri(), show(), covers(), Overlay(), predictiveBack()

### Community 20 - "Alerts.kt"
Cohesion: 0.14
Nodes (9): AlertReceiver, isHandled(), nextAlert(), RefreshWorker, Verdict, verdict(), CLOUDY, OVER (+1 more)

### Community 21 - "UpdateTest"
Cohesion: 0.30
Nodes (3): receive(), UpdateTest, Reply

### Community 22 - "Frieze.kt"
Cohesion: 0.06
Nodes (3): CalibrationCard(), eight(), reddened()

### Community 23 - "Target"
Cohesion: 0.11
Nodes (18): Target, Figure, Iss, Star, PortraitPainter, vivid(), vividColor(), portraitShare() (+10 more)

### Community 24 - "TonightWidget.kt"
Cohesion: 0.07
Nodes (4): phrase(), previewWidget(), TonightReceiver, TonightWidget

### Community 25 - "Showers.kt"
Cohesion: 0.21
Nodes (9): MoonGlare, NONE, SLIGHT, STRONG, showerOf(), ShowerPeak, solarLongitude(), whenSolarLongitude() (+1 more)

### Community 26 - "Place"
Cohesion: 0.05
Nodes (28): Place, Cities, City, fold(), match(), typos(), current(), locate() (+20 more)

### Community 31 - ".`les nouveaux gestes n'allouent rien`"
Cohesion: 0.06
Nodes (15): Cycle, Glide, shortened(), Focus, Tracing, Approach, hourOf(), HourTicks (+7 more)

### Community 33 - "Course"
Cohesion: 0.27
Nodes (5): Course, CurveCursor, CurveScale, drawCourse(), HeightCurve()

### Community 34 - "SkyTest.kt"
Cohesion: 0.27
Nodes (4): rad(), separation(), SkyTest, turn()

### Community 35 - "Download.kt"
Cohesion: 0.12
Nodes (5): Damaged, follow(), receiveRest(), isOnGitHub(), HttpURLConnection

### Community 36 - "SkyState"
Cohesion: 0.13
Nodes (15): magnitudeText(), Bearing, SkyState, brandStar(), Brightness(), Facts(), FigureFacts(), Hero() (+7 more)

### Community 37 - "Orbit"
Cohesion: 0.18
Nodes (11): standing(), describeDirection(), Orbit, Sgp4, portraitFrame(), Here, here(), hereIss() (+3 more)

### Community 38 - "SkyContent"
Cohesion: 0.13
Nodes (22): CameraChoice, CameraPanel(), CameraTrouble, BLOCKED, BUSY, MISSING, REFUSED, FrameRate (+14 more)

### Community 39 - ".`levers, culminations et couchers conformes a JPL Horizons`"
Cohesion: 0.28
Nodes (5): IssTest, body(), reference(), utc(), Worst

### Community 43 - "WelcomePages"
Cohesion: 0.17
Nodes (13): Accesses, cutsBackground(), Actions(), appearing(), DipperProgress(), FillingSky(), halo(), isSettled() (+5 more)

### Community 45 - "star"
Cohesion: 0.35
Nodes (4): night(), EventsTest, minutes(), star()

### Community 46 - "Online.kt"
Cohesion: 0.16
Nodes (3): parseClouds(), parseOrbit(), OnlineTest

### Community 47 - "Access"
Cohesion: 0.16
Nodes (10): Access, BATTERY, CAMERA, EXACT, INSTALL, NOTIFICATIONS, PLACE, NightTheme() (+2 more)

### Community 48 - "MoonPhase"
Cohesion: 0.17
Nodes (11): MoonPhase, moonPhase(), FIRST_QUARTER, FULL, LAST_QUARTER, NEW, WANING_CRESCENT, WANING_GIBBOUS (+3 more)

### Community 49 - "tonight"
Cohesion: 0.18
Nodes (18): bests(), moonEvents(), NightEvent, Best, Meteors, MoonRise, MoonSet, Station (+10 more)

### Community 50 - "Online"
Cohesion: 0.27
Nodes (6): Alerts, cloudsUrl(), Online, refreshWidgets(), widgetNight(), Architecture

### Community 52 - "SearchPanel"
Cohesion: 0.36
Nodes (9): Answer, find(), Found, NothingFound(), SearchPanel(), SearchSheet(), suggest(), SuggestionGrid() (+1 more)

### Community 53 - "PassageKind"
Cohesion: 0.40
Nodes (5): Passage, PassageKind, ALWAYS_UP, NEVER_UP, RISES_AND_SETS

### Community 56 - "SolarBody"
Cohesion: 0.17
Nodes (10): SolarBody, JUPITER, MARS, MERCURY, MOON, NEPTUNE, SATURN, SUN (+2 more)

### Community 57 - "TonightPage"
Cohesion: 0.18
Nodes (17): Clouds, AlertChoice, Alerts(), Meteors(), Notice(), PageRow(), PassRow(), portholeColor() (+9 more)

### Community 58 - "TextsTest"
Cohesion: 0.15
Nodes (8): Credit, sources(), Block, Mark, BULLET, TEXT, TITLE, TextsTest

### Community 59 - "SkyMesh"
Cohesion: 0.14
Nodes (5): SkyMesh, Streaks, touchScore(), Wave, Viewpoint

### Community 63 - "NightEvent"
Cohesion: 0.12
Nodes (19): isOver(), bandArt(), picture(), bandHeight(), BandScale, beads(), beadWidth(), coming() (+11 more)

### Community 64 - "Kindle.kt"
Cohesion: 0.06
Nodes (11): Halos, haloPaint(), StationPortrait, kindle(), Spark, cascade(), eased(), Rolling() (+3 more)

### Community 67 - "Trouble"
Cohesion: 0.11
Nodes (17): dropSessions(), install(), Trouble, BLOCKED, CANCELLED, DAMAGED, FOREIGN, INCOMPATIBLE (+9 more)

### Community 69 - "drawLine"
Cohesion: 0.23
Nodes (16): alarmClock(), arrival(), battery(), bell(), gilded(), halo(), Stars, tint() (+8 more)

### Community 70 - "IssPass"
Cohesion: 0.17
Nodes (7): announce(), passPicture(), IssPass, PassSight, drawDome(), Trail, durationText()

### Community 72 - "Ephemeris.kt"
Cohesion: 0.23
Nodes (4): Ephemeris, floatShader(), sample(), SkySample()

### Community 73 - "Catalog"
Cohesion: 0.07
Nodes (37): Catalog, Constellation, highlights(), blackbodyColor(), bolometricCorrection(), starRadius(), starTemperature(), eveningMonth() (+29 more)

### Community 74 - "Guide.kt"
Cohesion: 0.13
Nodes (4): lockAngle(), draw(), GuideSight(), Sight

### Community 75 - "Release.kt"
Cohesion: 0.13
Nodes (11): Answer, ERROR, FOUND, OFFLINE, TOO_SOON, UP_TO_DATE, Apk, parseRelease() (+3 more)

### Community 77 - "Compass"
Cohesion: 0.19
Nodes (3): Compass, CameraImage(), SkyScreen()

### Community 78 - "Tonight"
Cohesion: 0.37
Nodes (16): Tonight, fitting(), BandArt(), Label(), Line(), Moon(), MoonArt(), Night() (+8 more)

### Community 79 - "MissingPlaceArt"
Cohesion: 0.20
Nodes (6): CameraLayer(), ShutArt(), MissingPlaceArt(), nightStars(), cookie(), placeArt()

### Community 80 - "issCourse"
Cohesion: 0.32
Nodes (6): issCourse(), Glimpse, nextSight(), passes(), PassFinder, PassPoint

### Community 81 - "TimeArc"
Cohesion: 0.05
Nodes (22): TimeArc, timeArc(), ArcCursor, ClockFace, drawNight(), drawVeil(), nightBand(), NightScale (+14 more)

### Community 83 - "course"
Cohesion: 0.18
Nodes (10): altitudes(), course(), latitudeToSee(), Standing, GONE, HIDDEN, NEVER, RISES (+2 more)

### Community 85 - "heading"
Cohesion: 0.23
Nodes (9): cardinal(), constellationAt(), heading(), path(), Aim, AboutScreen(), CloseButton(), Fold() (+1 more)

### Community 87 - "Sky"
Cohesion: 0.15
Nodes (9): watch(), Sky, ArcMoon, faintestMagnitude(), interpolate(), SkyMeshTest, direction(), project() (+1 more)

### Community 107 - "SkyScreen"
Cohesion: 0.08
Nodes (23): Feel, CALM, LIVELY, NORMAL, Layer, CARDINALS, LAND, LINES (+15 more)

### Community 108 - "Updater.kt"
Cohesion: 0.11
Nodes (9): troubleOf(), Stage, Confirming, Downloading, Failed, Installing, Locked, Offered (+1 more)

### Community 109 - "Flight.kt"
Cohesion: 0.23
Nodes (5): Flight, FlightLayer(), flightPath(), CardScaffold(), overHandle()

### Community 113 - "UpdatePanel"
Cohesion: 0.32
Nodes (8): AccessArt(), GrantedMark(), ConfirmInstall(), NewsPanel(), NewsSheet(), Progress(), Received(), UpdatePanel()

### Community 114 - "Speed"
Cohesion: 0.40
Nodes (4): Speed, HOUR, MINUTE, MINUTES

### Community 118 - "Cover"
Cohesion: 0.40
Nodes (5): Cover, ABOUT, ACCESSES, SETTINGS, TONIGHT

### Community 126 - "bestSighting"
Cohesion: 0.20
Nodes (10): bestSighting(), darkEnough(), Night, NightKind, MIDNIGHT_SUN, NORMAL, POLAR_NIGHT, ofDate() (+2 more)

### Community 127 - "Shower"
Cohesion: 0.15
Nodes (13): Shower, DELTA_AQUARIIDS, DRACONIDS, ETA_AQUARIIDS, GEMINIDS, LEONIDS, LYRIDS, NORTHERN_TAURIDS (+5 more)

### Community 132 - "BeadRow"
Cohesion: 0.30
Nodes (10): Bead, BeadRow(), Frieze(), MeteorArt(), PassDome(), Pearl(), StarMark(), SunMark() (+2 more)

### Community 134 - "Link"
Cohesion: 0.31
Nodes (6): intent(), Link, Place, Tonight, Visit, takeLink()

## Knowledge Gaps
- **119 isolated node(s):** `TONIGHT`, `SETTINGS`, `ACCESSES`, `ABOUT`, `Offered` (+114 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 492 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **60 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `SkyState` connect `SkyState` to `SettingsScreen.kt`, `Pilot`, `.captureVariants`, `SkyInteractionTest`, `Viewpoint`, `SkyInteractionTest.kt`, `PlaceSheet.kt`, `SkyScreen.kt`, `Target`, `TargetSheet.kt`, `.`les nouveaux gestes n'allouent rien``, `MainActivity.kt`, `Course`, `Orbit`, `SkyContent`, `sin`, `instant`, `Online`, `SearchPanel`, `TonightPage`, `SkyMesh`, `Kindle.kt`, `drawLine`, `IssPass`, `Ephemeris.kt`, `Catalog`, `Guide.kt`, `Compass`, `TimeArc`, `heading`, `SkyScreen`, `Flight.kt`, `BeadRow`, `.page`?**
  _High betweenness centrality (0.113) - this node is a cross-community bridge._
- **Are the 9 inferred relationships involving `SkyState` (e.g. with `Bearing` and `Ephemeris`) actually correct?**
  _`SkyState` has 9 INFERRED edges - model-reasoned connections that need verification._
- **What connects `TONIGHT`, `SETTINGS`, `ACCESSES` to the rest of the system?**
  _119 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `SettingsScreen.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.05745814307458143 - nodes in this community are weakly interconnected._
- **Why does `Place` connect `Place` to `SettingsScreen.kt`, `.captureVariants`, `Events.kt`, `Viewpoint`, `PlaceSheet.kt`, `TonightWidget.kt`, `Settings.kt`, `.`les nouveaux gestes n'allouent rien``, `MainActivity.kt`, `.`levers, culminations et couchers conformes a JPL Horizons``, `nextShowers`, `sin`, `instant`, `star`, `Online.kt`, `MoonPhase`, `tonight`, `Online`, `TextsTest`, `sampleNight`, `NightEvent`, `SkyPainter.kt`, `instant`, `drawLine`, `IssPass`, `Ephemeris.kt`, `Compass`, `issCourse`, `TimeArc`, `WidgetScreenTest.kt`, `course`, `Sky`, `SkyScreen`, `bestSighting`, `.of`, `.page`?**
  _High betweenness centrality (0.091) - this node is a cross-community bridge._
- **Are the 19 inferred relationships involving `Sky` (e.g. with `watch()` and `Glimpse`) actually correct?**
  _`Sky` has 19 INFERRED edges - model-reasoned connections that need verification._
- **Should `Pilot` be split into smaller, more focused modules?**
  _Cohesion score 0.10569105691056911 - nodes in this community are weakly interconnected._