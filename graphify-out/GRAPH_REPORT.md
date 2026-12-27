# Graph Report - Astre  (2026-12-27)

## Corpus Check
- 135 files · ~146,707 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 49 file(s) not represented in the graph (top: .xml 29, .csv 7, .properties 3)
- WARNING: 49 of 198 files seen (25%) have no supported extractor and are missing from this graph entirely. It may look complete while representing only part of the codebase.

## Summary
- 2363 nodes · 7847 edges · 133 communities (68 shown, 65 thin omitted)
- Extraction: 92% EXTRACTED · 8% INFERRED · 0% AMBIGUOUS · INFERRED: 654 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `153ac9e9`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- TargetSheet.kt
- Pilot
- TargetScreenTest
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
- Target
- Spot
- BearingTest
- Settings.kt
- .`les nouveaux gestes n'allouent rien`
- MainActivity
- HeightCurve.kt
- CameraScreenTest
- Download.kt
- SkyState
- CaptureTest
- SkyContent
- .`levers, culminations et couchers conformes a JPL Horizons`
- SkyScreenTest
- sin
- WelcomePages
- instant
- course
- Online.kt
- Release
- MoonPhase
- tonight
- Online
- Lens
- Place
- TimeArc
- drawLine
- Welcome.kt
- SolarBody
- TonightPage
- TextsTest
- SkyMesh
- TargetTest
- SkySearch
- AlertsTest
- NightEvent
- Kindle.kt
- SkyPainter.kt
- Trouble
- drawLine
- IssPass
- MotionTest
- Ephemeris.kt
- Catalog
- TimeArcPanel.kt
- Release.kt
- Immersion
- Compass
- Tonight
- MissingPlaceArt
- issCourse
- drawNight
- WidgetScreenTest.kt
- Variant
- Clouds
- AboutScreen
- Locator.kt
- Sky
- Source.kt
- SkyScreen
- Updater.kt
- Flight.kt
- Theme.kt
- UpdateTest.kt
- .captureVariants
- Speed
- CatalogTest
- .place
- Cover
- Sgp4Test
- FriezeContrastTest.kt
- .`passages de Skyfield, a cinq secondes et un dixieme de degre pres`
- Showers.kt
- ui/Portrait.kt
- Trail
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
- `Architecture` --references--> `SkyPainter`  [INFERRED]
  CLAUDE.md → app/src/main/kotlin/com/karelisio/astre/sky/SkyPainter.kt
- `Architecture` --references--> `SkyState`  [INFERRED]
  CLAUDE.md → app/src/main/kotlin/com/karelisio/astre/sky/SkyState.kt
- `Architecture` --references--> `Flight`  [INFERRED]
  CLAUDE.md → app/src/main/kotlin/com/karelisio/astre/ui/Flight.kt
- `Architecture` --references--> `Stage`  [INFERRED]
  CLAUDE.md → app/src/main/kotlin/com/karelisio/astre/update/Updater.kt
- `Architecture` --references--> `Updater`  [INFERRED]
  CLAUDE.md → app/src/main/kotlin/com/karelisio/astre/update/Updater.kt

## Import Cycles
- None detected.

## Communities (133 total, 65 thin omitted)

### Community 1 - "Pilot"
Cohesion: 0.16
Nodes (5): turn(), Pilot, direction(), project(), ViewpointTest

### Community 3 - "on"
Cohesion: 0.08
Nodes (23): secrets, uses, with, jobs, android, name, on, pull_request (+15 more)

### Community 4 - "Events.kt"
Cohesion: 0.17
Nodes (7): bestSighting(), isUp(), night(), ofDate(), position(), Sighting, sunCrossing()

### Community 5 - "SkyInteractionTest"
Cohesion: 0.21
Nodes (3): CameraChoice, AstreTheme(), SkyInteractionTest

### Community 6 - "Type.kt"
Cohesion: 0.13
Nodes (5): cascade(), Rolling(), swap(), tappable(), title()

### Community 7 - "OrientationFilterTest.kt"
Cohesion: 0.29
Nodes (3): OrientationFilter, slerp(), OrientationFilterTest

### Community 8 - "Astre"
Cohesion: 0.22
Nodes (8): Astre, Build local, Choix simples, Les 4 secrets de signature, Première installation, Sources et licences, Sur un Honor ou un Huawei, Étapes manuelles

### Community 9 - "Viewpoint"
Cohesion: 0.17
Nodes (4): markBody(), shade(), SkyPainter, traceSeconds()

### Community 11 - "Nouveautés d'Astre"
Cohesion: 0.29
Nodes (6): 0.1.0, 0.2.0, 0.3.0, 0.4.0, 1.0.0, Nouveautés d'Astre

### Community 15 - "build_assets.py"
Cohesion: 0.10
Nodes (16): build_cities(), build_constellations(), build_globes(), build_milky_way(), build_stars(), designation(), distance(), fill() (+8 more)

### Community 16 - "Atmosphere"
Cohesion: 0.25
Nodes (3): Atmosphere, interpolate(), AtmosphereTest

### Community 17 - "SkyInteractionTest.kt"
Cohesion: 0.07
Nodes (4): refusesForGood(), rememberAccesses(), feel(), feelToggle()

### Community 19 - "SkyScreen.kt"
Cohesion: 0.04
Nodes (5): appSettings(), ownUri(), show(), reddened(), covers()

### Community 20 - "Alerts.kt"
Cohesion: 0.13
Nodes (12): AlertReceiver, Alerts, isHandled(), nextAlert(), RefreshWorker, Verdict, verdict(), CLOUDY (+4 more)

### Community 23 - "Target"
Cohesion: 0.11
Nodes (9): PortraitPainter, Halos, haloPaint(), StationPortrait, eventArt(), moonArt(), night(), pearl() (+1 more)

### Community 24 - "TonightWidget.kt"
Cohesion: 0.06
Nodes (8): SkyAssets, title(), phrase(), previewWidget(), sampleNight(), shortName(), TonightReceiver, TonightWidget

### Community 25 - "Target"
Cohesion: 0.14
Nodes (29): eveningMonth(), isIn(), lightAge(), lightYears(), magnitude(), magnitudeText(), rounded(), solarDistance() (+21 more)

### Community 26 - "Spot"
Cohesion: 0.16
Nodes (15): Spot, coordinates(), Locating, FAILED, IDLE, REFUSED, SEARCHING, LocatingMessage() (+7 more)

### Community 31 - ".`les nouveaux gestes n'allouent rien`"
Cohesion: 0.06
Nodes (16): Cycle, Glide, shortened(), Focus, Tracing, Approach, GuideSight(), hourOf() (+8 more)

### Community 33 - "HeightCurve.kt"
Cohesion: 0.11
Nodes (10): Course, textPaint(), ArcCursor, ClockFace, brandPolygon(), brandStar(), CurveCursor, CurveScale (+2 more)

### Community 34 - "CameraScreenTest"
Cohesion: 0.17
Nodes (9): CameraLayer(), CameraPanel(), CameraTrouble, BLOCKED, BUSY, MISSING, REFUSED, CameraSheet() (+1 more)

### Community 35 - "Download.kt"
Cohesion: 0.13
Nodes (6): Damaged, follow(), receive(), receiveRest(), Apk, HttpURLConnection

### Community 36 - "SkyState"
Cohesion: 0.12
Nodes (6): Bearing, lockAngle(), SkyState, draw(), Moment(), Night()

### Community 37 - "CaptureTest"
Cohesion: 0.13
Nodes (4): CaptureTest, IconTest, IssScreenTest, PortraitTest

### Community 38 - "SkyContent"
Cohesion: 0.17
Nodes (17): FrameRate, Appearing(), bottomShade(), DateDialog(), FollowButton(), Frames(), Header(), Overlay() (+9 more)

### Community 39 - ".`levers, culminations et couchers conformes a JPL Horizons`"
Cohesion: 0.22
Nodes (10): minutes(), body(), reference(), star(), utc(), Worst, rad(), separation() (+2 more)

### Community 42 - "sin"
Cohesion: 0.14
Nodes (4): constellationAt(), bolometricCorrection(), starRadius(), Aim

### Community 43 - "WelcomePages"
Cohesion: 0.13
Nodes (19): Access, BATTERY, CAMERA, EXACT, INSTALL, NOTIFICATIONS, PLACE, Accesses (+11 more)

### Community 44 - "instant"
Cohesion: 0.19
Nodes (9): Answer, find(), Found, NothingFound(), SearchPanel(), SearchSheet(), suggest(), SuggestionGrid() (+1 more)

### Community 45 - "course"
Cohesion: 0.20
Nodes (8): course(), Passage, passage(), PassageKind, ALWAYS_UP, NEVER_UP, RISES_AND_SETS, EventsTest

### Community 47 - "Release"
Cohesion: 0.23
Nodes (9): NightTheme(), RedNightBars(), NewsPanel(), NewsSheet(), Progress(), Received(), UpdatePanel(), UpdateSheet() (+1 more)

### Community 48 - "MoonPhase"
Cohesion: 0.17
Nodes (11): MoonPhase, moonPhase(), FIRST_QUARTER, FULL, LAST_QUARTER, NEW, WANING_CRESCENT, WANING_GIBBOUS (+3 more)

### Community 49 - "tonight"
Cohesion: 0.18
Nodes (18): bests(), moonEvents(), NightEvent, Best, Meteors, MoonRise, MoonSet, Station (+10 more)

### Community 50 - "Online"
Cohesion: 0.25
Nodes (5): cloudsUrl(), Online, Received, Source, widgetNight()

### Community 52 - "Place"
Cohesion: 0.29
Nodes (4): Place, Cities, City, CitiesTest

### Community 53 - "TimeArc"
Cohesion: 0.26
Nodes (3): TimeArc, timeArc(), TimeArcTest

### Community 54 - "drawLine"
Cohesion: 0.23
Nodes (8): Bead, drawLine(), drawNight(), drawVeil(), Frieze(), nightBand(), NightScale, skyTint()

### Community 56 - "SolarBody"
Cohesion: 0.08
Nodes (11): SolarBody, JUPITER, MARS, MERCURY, MOON, NEPTUNE, SATURN, SUN (+3 more)

### Community 57 - "TonightPage"
Cohesion: 0.23
Nodes (17): AlertChoice, Alerts(), Header(), Meteors(), Notice(), PageRow(), PassRow(), portholeColor() (+9 more)

### Community 58 - "TextsTest"
Cohesion: 0.15
Nodes (8): Credit, sources(), Block, Mark, BULLET, TEXT, TITLE, TextsTest

### Community 59 - "SkyMesh"
Cohesion: 0.13
Nodes (6): SkyMesh, Streaks, touchScore(), vivid(), Wave, Viewpoint

### Community 60 - "TargetTest"
Cohesion: 0.23
Nodes (3): latitudeToSee(), starKind(), TargetTest

### Community 61 - "SkySearch"
Cohesion: 0.23
Nodes (7): fold(), match(), typos(), foldStar(), SkySearch, Entry, SkySearchTest

### Community 63 - "NightEvent"
Cohesion: 0.12
Nodes (19): isOver(), bandArt(), picture(), bandHeight(), BandScale, beads(), beadWidth(), coming() (+11 more)

### Community 64 - "Kindle.kt"
Cohesion: 0.16
Nodes (3): kindle(), Spark, eased()

### Community 67 - "Trouble"
Cohesion: 0.11
Nodes (17): dropSessions(), install(), Trouble, BLOCKED, CANCELLED, DAMAGED, FOREIGN, INCOMPATIBLE (+9 more)

### Community 69 - "drawLine"
Cohesion: 0.21
Nodes (16): AccessArt(), alarmClock(), arrival(), battery(), bell(), gilded(), GrantedMark(), halo() (+8 more)

### Community 70 - "IssPass"
Cohesion: 0.19
Nodes (8): announce(), passPicture(), cardinal(), IssPass, nextSight(), PassSight, drawDome(), durationText()

### Community 72 - "Ephemeris.kt"
Cohesion: 0.23
Nodes (4): Ephemeris, floatShader(), sample(), SkySample()

### Community 73 - "Catalog"
Cohesion: 0.05
Nodes (45): Catalog, Constellation, highlights(), Standing, standing(), GONE, HIDDEN, NEVER (+37 more)

### Community 75 - "Release.kt"
Cohesion: 0.11
Nodes (10): Answer, ERROR, FOUND, OFFLINE, TOO_SOON, UP_TO_DATE, isOnGitHub(), parseRelease() (+2 more)

### Community 76 - "Immersion"
Cohesion: 0.33
Nodes (3): Immersion, lens(), LensTest

### Community 77 - "Compass"
Cohesion: 0.15
Nodes (3): Compass, multiply(), turnBefore()

### Community 78 - "Tonight"
Cohesion: 0.40
Nodes (15): Tonight, fitting(), BandArt(), Label(), Line(), Moon(), MoonArt(), Night() (+7 more)

### Community 79 - "MissingPlaceArt"
Cohesion: 0.22
Nodes (6): AlignHint(), ShutArt(), MissingPlaceArt(), nightStars(), cookie(), placeArt()

### Community 80 - "issCourse"
Cohesion: 0.35
Nodes (5): issCourse(), Glimpse, passes(), PassFinder, PassPoint

### Community 81 - "drawNight"
Cohesion: 0.16
Nodes (9): ArcInks, ArcShape, arcTint(), drawNight(), drawStation(), moonPath(), PlayButton(), TimeArcPanel() (+1 more)

### Community 83 - "Variant"
Cohesion: 0.23
Nodes (6): Variant, DARK, LARGE, LIGHT, RED, PlacePanelTest

### Community 85 - "AboutScreen"
Cohesion: 0.60
Nodes (4): AboutScreen(), CloseButton(), Fold(), Page()

### Community 87 - "Sky"
Cohesion: 0.15
Nodes (7): altitudes(), Sky, ArcMoon, faintestMagnitude(), Relief, Plane, SkyMeshTest

### Community 107 - "SkyScreen"
Cohesion: 0.08
Nodes (24): Feel, CALM, LIVELY, NORMAL, Layer, CARDINALS, LAND, LINES (+16 more)

### Community 108 - "Updater.kt"
Cohesion: 0.10
Nodes (10): ConfirmInstall(), troubleOf(), Stage, Confirming, Downloading, Failed, Installing, Locked (+2 more)

### Community 109 - "Flight.kt"
Cohesion: 0.23
Nodes (5): Flight, FlightLayer(), flightPath(), CardScaffold(), overHandle()

### Community 114 - "Speed"
Cohesion: 0.40
Nodes (4): Speed, HOUR, MINUTE, MINUTES

### Community 118 - "Cover"
Cohesion: 0.40
Nodes (5): Cover, ABOUT, ACCESSES, SETTINGS, TONIGHT

### Community 127 - "Showers.kt"
Cohesion: 0.08
Nodes (29): Night, NightKind, MIDNIGHT_SUN, NORMAL, POLAR_NIGHT, MoonGlare, NONE, SLIGHT (+21 more)

### Community 132 - "BeadRow"
Cohesion: 0.47
Nodes (6): BeadRow(), MeteorArt(), PassDome(), Pearl(), StarMark(), SunMark()

### Community 134 - "Link"
Cohesion: 0.31
Nodes (6): intent(), Link, Place, Tonight, Visit, takeLink()

## Knowledge Gaps
- **119 isolated node(s):** `TONIGHT`, `SETTINGS`, `ACCESSES`, `ABOUT`, `Offered` (+114 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 492 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **65 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `SkyState` connect `SkyState` to `TargetSheet.kt`, `Pilot`, `TargetScreenTest`, `SkyInteractionTest`, `Viewpoint`, `SkyInteractionTest.kt`, `PlaceSheet.kt`, `SkyScreen.kt`, `Alerts.kt`, `TonightWidget.kt`, `Target`, `SettingsScreen.kt`, `.`les nouveaux gestes n'allouent rien``, `MainActivity`, `HeightCurve.kt`, `CameraScreenTest`, `CaptureTest`, `SkyContent`, `SkyScreenTest`, `sin`, `instant`, `Online`, `TimeArc`, `drawLine`, `TonightPage`, `SkyMesh`, `drawLine`, `IssPass`, `MotionTest`, `Ephemeris.kt`, `Catalog`, `TimeArcPanel.kt`, `Immersion`, `drawNight`, `SkyScreen`, `Flight.kt`, `.captureVariants`, `ui/Portrait.kt`, `BeadRow`, `.page`?**
  _High betweenness centrality (0.117) - this node is a cross-community bridge._
- **Are the 9 inferred relationships involving `SkyState` (e.g. with `Bearing` and `Ephemeris`) actually correct?**
  _`SkyState` has 9 INFERRED edges - model-reasoned connections that need verification._
- **What connects `TONIGHT`, `SETTINGS`, `ACCESSES` to the rest of the system?**
  _119 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `TargetSheet.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.08325624421831637 - nodes in this community are weakly interconnected._
- **Why does `Place` connect `Place` to `TargetScreenTest`, `Events.kt`, `Viewpoint`, `PlaceSheet.kt`, `SkyScreen.kt`, `TonightWidget.kt`, `Spot`, `SettingsScreen.kt`, `Settings.kt`, `.`les nouveaux gestes n'allouent rien``, `SkyState`, `.`levers, culminations et couchers conformes a JPL Horizons``, `SkyScreenTest`, `sin`, `instant`, `course`, `Online.kt`, `MoonPhase`, `tonight`, `Online`, `TimeArc`, `SolarBody`, `TextsTest`, `NightEvent`, `SkyPainter.kt`, `instant`, `drawLine`, `IssPass`, `Ephemeris.kt`, `Catalog`, `Compass`, `issCourse`, `WidgetScreenTest.kt`, `Clouds`, `Locator.kt`, `Sky`, `SkyScreen`, `OnlineTest.kt`, `Showers.kt`, `.page`?**
  _High betweenness centrality (0.059) - this node is a cross-community bridge._
- **Are the 19 inferred relationships involving `Sky` (e.g. with `watch()` and `Glimpse`) actually correct?**
  _`Sky` has 19 INFERRED edges - model-reasoned connections that need verification._
- **Should `on` be split into smaller, more focused modules?**
  _Cohesion score 0.08333333333333333 - nodes in this community are weakly interconnected._