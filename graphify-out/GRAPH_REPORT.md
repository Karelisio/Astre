# Graph Report - Astre  (2026-12-27)

## Corpus Check
- 110 files · ~115,367 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 42 file(s) not represented in the graph (top: .xml 22, .csv 7, .properties 3)
- WARNING: 42 of 165 files seen (25%) have no supported extractor and are missing from this graph entirely. It may look complete while representing only part of the codebase.

## Summary
- 1854 nodes · 5886 edges · 109 communities (51 shown, 58 thin omitted)
- Extraction: 92% EXTRACTED · 8% INFERRED · 0% AMBIGUOUS · INFERRED: 453 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `3a7bc3d6`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- TargetSheet.kt
- Pilot
- SkyContent
- on
- Events.kt
- SkyInteractionTest.kt
- Type.kt
- Iss.kt
- Astre
- Viewpoint
- Nouveautés d'Astre
- build_assets.py
- TimeArcPanel
- bestSighting
- Alerts.kt
- SolarBody
- Frieze.kt
- Target
- Showers.kt
- PlacePanelTest.kt
- HeightCurve.kt
- RedNight.kt
- Catalog
- MainActivity.kt
- Course
- TonightScreen.kt
- Target.kt
- SkyState
- Words.kt
- .`levers, culminations et couchers conformes a JPL Horizons`
- Target
- IssPass
- Atmosphere
- star
- Online.kt
- WidgetScreenTest.kt
- MoonPhase
- tonight
- Online
- SkyStateTest
- SearchPanel
- Astre
- TimeArc
- TimeArcPanel.kt
- SolarBody
- heading
- Clouds
- SkyMesh
- TargetTest
- TonightWords.kt
- AlertsTest
- NightEvent
- Link
- sky/Portrait.kt
- Locator.kt
- star
- .moveTo
- BeadRow
- Received
- Ephemeris.kt
- .of
- Lens
- FriezeContrastTest.kt
- Tonight
- Art.kt
- Context
- ClockFace
- ViewpointTest.kt
- Source.kt
- SettingsStore
- SkyState.kt
- BearingTest
- Theme.kt
- CaptureTest
- .page
- TimeArcPanel.kt

## God Nodes (most connected - your core abstractions)
1. `SkyState` - 121 edges
2. `Sky` - 80 edges
3. `Place` - 74 edges
4. `Target` - 67 edges
5. `PortraitPainter` - 51 edges
6. `Catalog` - 45 edges
7. `SkyContent()` - 42 edges
8. `Viewpoint` - 40 edges
9. `SolarBody` - 38 edges
10. `IssPass` - 36 edges

## Surprising Connections (you probably didn't know these)
- `Standards` --references--> `SkyMeshTest`  [INFERRED]
  CLAUDE.md → app/src/test/kotlin/com/karelisio/astre/sky/SkyMeshTest.kt
- `Architecture` --references--> `tonight()`  [INFERRED]
  CLAUDE.md → app/src/main/kotlin/com/karelisio/astre/astro/Tonight.kt
- `Architecture` --references--> `Pilot`  [INFERRED]
  CLAUDE.md → app/src/main/kotlin/com/karelisio/astre/sky/Pilot.kt
- `Architecture` --references--> `SettingsStore`  [INFERRED]
  CLAUDE.md → app/src/main/kotlin/com/karelisio/astre/data/Settings.kt
- `Architecture` --references--> `PortraitPainter`  [INFERRED]
  CLAUDE.md → app/src/main/kotlin/com/karelisio/astre/sky/Portrait.kt

## Import Cycles
- None detected.

## Communities (109 total, 58 thin omitted)

### Community 2 - "SkyContent"
Cohesion: 0.05
Nodes (35): CameraChoice, CameraPanel(), CameraTrouble, BLOCKED, BUSY, MISSING, REFUSED, rememberPortraitPainter() (+27 more)

### Community 3 - "on"
Cohesion: 0.08
Nodes (23): secrets, uses, with, jobs, android, name, on, pull_request (+15 more)

### Community 4 - "Events.kt"
Cohesion: 0.09
Nodes (7): isUp(), NightKind, MIDNIGHT_SUN, NORMAL, POLAR_NIGHT, position(), sunCrossing()

### Community 5 - "SkyInteractionTest.kt"
Cohesion: 0.06
Nodes (9): Compass, OrientationFilter, multiply(), slerp(), turnBefore(), SkyScreen(), AstreTheme(), OrientationFilterTest (+1 more)

### Community 7 - "Iss.kt"
Cohesion: 0.27
Nodes (6): issCourse(), Glimpse, nextSight(), passes(), PassFinder, PassPoint

### Community 8 - "Astre"
Cohesion: 0.25
Nodes (7): Astre, Build local, Choix simples, Les 4 secrets de signature, Première installation, Sources et licences, Étapes manuelles

### Community 9 - "Viewpoint"
Cohesion: 0.13
Nodes (7): Labels, haloPaint(), markBody(), shade(), SkyPainter, Trail, Viewpoint

### Community 11 - "Nouveautés d'Astre"
Cohesion: 0.40
Nodes (4): 0.1.0, 0.2.0, 0.3.0, Nouveautés d'Astre

### Community 15 - "build_assets.py"
Cohesion: 0.10
Nodes (16): build_cities(), build_constellations(), build_globes(), build_milky_way(), build_stars(), designation(), distance(), fill() (+8 more)

### Community 16 - "TimeArcPanel"
Cohesion: 0.10
Nodes (13): TimeArc, ArcCursor, ArcInks, ArcShape, arcTint(), asHour(), drawNight(), drawStation() (+5 more)

### Community 17 - "bestSighting"
Cohesion: 0.19
Nodes (10): bestSighting(), darkEnough(), ofDate(), Passage, passage(), PassageKind, ALWAYS_UP, NEVER_UP (+2 more)

### Community 20 - "Alerts.kt"
Cohesion: 0.11
Nodes (10): AlertReceiver, isHandled(), nextAlert(), RefreshWorker, Verdict, verdict(), CLOUDY, OVER (+2 more)

### Community 22 - "Frieze.kt"
Cohesion: 0.06
Nodes (3): CalibrationCard(), eight(), MissingPlaceArt()

### Community 25 - "Showers.kt"
Cohesion: 0.10
Nodes (25): Night, MoonGlare, NONE, SLIGHT, STRONG, nextShowers(), Shower, DELTA_AQUARIIDS (+17 more)

### Community 26 - "PlacePanelTest.kt"
Cohesion: 0.06
Nodes (26): Cities, City, fold(), match(), typos(), Spot, foldStar(), SkySearch (+18 more)

### Community 27 - "HeightCurve.kt"
Cohesion: 0.10
Nodes (3): textPaint(), brandPolygon(), brandStar()

### Community 31 - "Catalog"
Cohesion: 0.16
Nodes (8): Catalog, Constellation, starTemperature(), isIn(), name(), SkyAssets, home(), target()

### Community 32 - "MainActivity.kt"
Cohesion: 0.11
Nodes (5): MainActivity, OnPreDrawListener, NightTheme(), RedNightBars(), previewWidget()

### Community 33 - "Course"
Cohesion: 0.37
Nodes (5): Course, CurveCursor, CurveScale, drawCourse(), HeightCurve()

### Community 35 - "Target.kt"
Cohesion: 0.27
Nodes (9): eveningMonth(), lightAge(), lightYears(), magnitude(), rounded(), solarDistance(), starDistance(), vectors() (+1 more)

### Community 36 - "SkyState"
Cohesion: 0.13
Nodes (5): Bearing, lockAngle(), SkyState, draw(), DateDialog()

### Community 37 - "Words.kt"
Cohesion: 0.12
Nodes (18): Standing, standing(), GONE, HIDDEN, NEVER, RISES, TOO_BRIGHT, VISIBLE (+10 more)

### Community 39 - ".`levers, culminations et couchers conformes a JPL Horizons`"
Cohesion: 0.16
Nodes (9): IssTest, body(), Worst, Sgp4Test, Case, rad(), separation(), SkyTest (+1 more)

### Community 41 - "Target"
Cohesion: 0.18
Nodes (23): magnitudeText(), Target, Figure, Iss, Star, vivid(), vividColor(), Portrait() (+15 more)

### Community 43 - "IssPass"
Cohesion: 0.19
Nodes (8): announce(), passPicture(), cardinal(), IssPass, PassSight, Station, drawDome(), durationText()

### Community 44 - "Atmosphere"
Cohesion: 0.25
Nodes (3): Atmosphere, interpolate(), AtmosphereTest

### Community 45 - "star"
Cohesion: 0.30
Nodes (6): night(), EventsTest, minutes(), reference(), star(), utc()

### Community 46 - "Online.kt"
Cohesion: 0.16
Nodes (3): parseClouds(), parseOrbit(), OnlineTest

### Community 48 - "MoonPhase"
Cohesion: 0.17
Nodes (11): MoonPhase, moonPhase(), FIRST_QUARTER, FULL, LAST_QUARTER, NEW, WANING_CRESCENT, WANING_GIBBOUS (+3 more)

### Community 49 - "tonight"
Cohesion: 0.15
Nodes (17): moonEvents(), NightEvent, Best, Meteors, MoonRise, MoonSet, Outlook, outlook() (+9 more)

### Community 50 - "Online"
Cohesion: 0.25
Nodes (6): Alerts, cloudsUrl(), Online, refreshWidgets(), widgetNight(), Architecture

### Community 52 - "SearchPanel"
Cohesion: 0.36
Nodes (9): Answer, find(), Found, NothingFound(), SearchPanel(), SearchSheet(), suggest(), SuggestionGrid() (+1 more)

### Community 53 - "Astre"
Cohesion: 0.33
Nodes (5): Astre, Commandes, Délégation, graphify, Standards

### Community 55 - "TimeArcPanel.kt"
Cohesion: 0.07
Nodes (4): kind(), GuideSight(), Sight, subtitle()

### Community 56 - "SolarBody"
Cohesion: 0.15
Nodes (11): SolarBody, JUPITER, MARS, MERCURY, MOON, NEPTUNE, SATURN, SUN (+3 more)

### Community 57 - "heading"
Cohesion: 0.22
Nodes (17): heading(), path(), AlertChoice, Alerts(), Meteors(), Notice(), PageRow(), PassRow() (+9 more)

### Community 58 - "Clouds"
Cohesion: 0.22
Nodes (8): Clouds, drawLine(), drawNight(), drawVeil(), Frieze(), nightBand(), NightScale, skyTint()

### Community 59 - "SkyMesh"
Cohesion: 0.15
Nodes (6): faintestMagnitude(), Relief, Plane, SkyMesh, touchScore(), SkyMeshTest

### Community 60 - "TargetTest"
Cohesion: 0.15
Nodes (9): altitudes(), course(), highlights(), latitudeToSee(), Sky, starKind(), ArcMoon, bests() (+1 more)

### Community 61 - "TonightWords.kt"
Cohesion: 0.30
Nodes (12): local(), dates(), details(), eveningOf(), halfHour(), headline(), nightDates(), reign() (+4 more)

### Community 63 - "NightEvent"
Cohesion: 0.14
Nodes (18): isOver(), bandArt(), bandHeight(), BandScale, beads(), beadWidth(), coming(), Layout (+10 more)

### Community 64 - "Link"
Cohesion: 0.36
Nodes (6): intent(), Link, Place, Tonight, Visit, takeLink()

### Community 69 - ".moveTo"
Cohesion: 0.21
Nodes (8): AlignHint(), CameraLayer(), ShutArt(), shutter(), hills(), missingPlace(), nightLand(), sparkle()

### Community 70 - "BeadRow"
Cohesion: 0.38
Nodes (8): BeadRow(), MeteorArt(), PassDome(), Pearl(), StarMark(), SunMark(), nightColor(), Header()

### Community 74 - "Lens"
Cohesion: 0.18
Nodes (6): Immersion, Lens, CameraImage(), lensOf(), lens(), LensTest

### Community 78 - "Tonight"
Cohesion: 0.39
Nodes (16): Tonight, fitting(), BandArt(), Label(), Line(), Moon(), MoonArt(), Night() (+8 more)

### Community 79 - "Art.kt"
Cohesion: 0.19
Nodes (10): portraitShare(), nightStars(), cookie(), eventArt(), moonArt(), night(), pearl(), picture() (+2 more)

### Community 83 - "Context"
Cohesion: 0.21
Nodes (3): sampleNight(), TonightReceiver, TonightWidget

### Community 87 - "ViewpointTest.kt"
Cohesion: 0.35
Nodes (3): direction(), project(), ViewpointTest

### Community 108 - "SkyState.kt"
Cohesion: 0.15
Nodes (4): constellationAt(), bolometricCorrection(), starRadius(), Aim

### Community 114 - "TimeArcPanel.kt"
Cohesion: 0.08
Nodes (4): Speed, HOUR, MINUTE, MINUTES

## Knowledge Gaps
- **76 isolated node(s):** `BRIGHT`, `CLEAR`, `BREAK`, `PARTLY`, `OVERCAST` (+71 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 405 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **58 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `SkyState` connect `SkyState` to `TargetSheet.kt`, `Pilot`, `SkyContent`, `SkyInteractionTest.kt`, `Viewpoint`, `TimeArcPanel`, `PlaceSheet.kt`, `SkyScreen.kt`, `SolarBody`, `HeightCurve.kt`, `Catalog`, `MainActivity.kt`, `Course`, `TonightScreen.kt`, `Words.kt`, `Target`, `IssPass`, `Online`, `SkyStateTest`, `SearchPanel`, `TimeArc`, `TimeArcPanel.kt`, `heading`, `Clouds`, `.moveTo`, `BeadRow`, `Ephemeris.kt`, `Lens`, `ClockFace`, `SettingsStore`, `SkyState.kt`, `.page`, `TimeArcPanel.kt`?**
  _High betweenness centrality (0.115) - this node is a cross-community bridge._
- **Are the 7 inferred relationships involving `SkyState` (e.g. with `Bearing` and `Ephemeris`) actually correct?**
  _`SkyState` has 7 INFERRED edges - model-reasoned connections that need verification._
- **What connects `BRIGHT`, `CLEAR`, `BREAK` to the rest of the system?**
  _76 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `TargetSheet.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.10052910052910052 - nodes in this community are weakly interconnected._
- **Why does `Place` connect `SolarBody` to `SkyContent`, `Events.kt`, `SkyInteractionTest.kt`, `Iss.kt`, `Viewpoint`, `TimeArcPanel`, `bestSighting`, `PlaceSheet.kt`, `TonightWidget.kt`, `Showers.kt`, `PlacePanelTest.kt`, `HeightCurve.kt`, `Settings.kt`, `MainActivity.kt`, `SkyState`, `OnlineTest.kt`, `sin`, `IssPass`, `star`, `Online.kt`, `WidgetScreenTest.kt`, `MoonPhase`, `tonight`, `Online`, `SkyStateTest`, `TimeArc`, `SkyMesh`, `TargetTest`, `NightEvent`, `instant`, `Locator.kt`, `.moveTo`, `Ephemeris.kt`, `.of`, `WidgetScreenTest.kt`, `Context`, `SettingsStore`, `SkyState.kt`, `.page`?**
  _High betweenness centrality (0.085) - this node is a cross-community bridge._
- **Are the 19 inferred relationships involving `Sky` (e.g. with `watch()` and `Glimpse`) actually correct?**
  _`Sky` has 19 INFERRED edges - model-reasoned connections that need verification._
- **Should `SkyContent` be split into smaller, more focused modules?**
  _Cohesion score 0.05277262420119563 - nodes in this community are weakly interconnected._