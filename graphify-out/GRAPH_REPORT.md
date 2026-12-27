# Graph Report - Astre  (2026-12-27)

## Corpus Check
- 99 files · ~103,148 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 37 file(s) not represented in the graph (top: .xml 18, .csv 7, (none) 2)
- WARNING: 37 of 148 files seen (25%) have no supported extractor and are missing from this graph entirely. It may look complete while representing only part of the codebase.

## Summary
- 1578 nodes · 4846 edges · 79 communities (47 shown, 32 thin omitted)
- Extraction: 92% EXTRACTED · 8% INFERRED · 0% AMBIGUOUS · INFERRED: 373 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `bbccb664`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- Pilot
- TargetScreenTest
- on
- Events.kt
- SkyInteractionTest.kt
- Type.kt
- SkyPainter.kt
- Astre
- Viewpoint
- Nouveautés d'Astre
- build_assets.py
- TimeArcPanel
- StationPortrait
- PlaceSheet.kt
- SkyScreen.kt
- Alerts.kt
- Sky.kt
- Frieze.kt
- Target
- Sky
- Showers.kt
- Locating
- RedNight.kt
- Settings.kt
- Catalog
- MainActivity.kt
- Course
- Theme.kt
- .fiche
- SkyState
- Words.kt
- SkyContent
- .`levers, culminations et couchers conformes a JPL Horizons`
- AlertsTest.kt
- Facts
- SkyState.kt
- Atmosphere
- star
- Online.kt
- bestSighting
- MoonPhase
- tonight
- Online
- SkyStateTest
- SearchPanel
- SkyMeshTest
- TimeArc
- Speed
- TonightPage
- Clouds
- SkyMesh
- TargetTest
- TonightWords.kt
- AlertsTest
- PlacePanelTest.kt
- Shower
- .search
- SkySearch
- Locator.kt
- SettingsStore
- .moveTo
- BeadRow
- Received
- Ephemeris.kt
- .of
- BearingTest
- nextShowers
- .page
- Place
- PassageKind

## God Nodes (most connected - your core abstractions)
1. `SkyState` - 116 edges
2. `Sky` - 74 edges
3. `Place` - 67 edges
4. `Target` - 58 edges
5. `PortraitPainter` - 43 edges
6. `Catalog` - 41 edges
7. `IssPass` - 36 edges
8. `Viewpoint` - 35 edges
9. `SkyPainter` - 33 edges
10. `SkyContent()` - 33 edges

## Surprising Connections (you probably didn't know these)
- `Architecture` --references--> `Course`  [INFERRED]
  CLAUDE.md → app/src/main/kotlin/com/karelisio/astre/astro/Course.kt
- `Architecture` --references--> `Sgp4`  [INFERRED]
  CLAUDE.md → app/src/main/kotlin/com/karelisio/astre/astro/Sgp4.kt
- `Architecture` --references--> `Target`  [INFERRED]
  CLAUDE.md → app/src/main/kotlin/com/karelisio/astre/astro/Target.kt
- `Architecture` --references--> `tonight()`  [INFERRED]
  CLAUDE.md → app/src/main/kotlin/com/karelisio/astre/astro/Tonight.kt
- `Architecture` --references--> `SettingsStore`  [INFERRED]
  CLAUDE.md → app/src/main/kotlin/com/karelisio/astre/data/Settings.kt

## Import Cycles
- None detected.

## Communities (79 total, 32 thin omitted)

### Community 2 - "TargetScreenTest"
Cohesion: 0.10
Nodes (10): CaptureTest, Variant, DARK, LARGE, LIGHT, RED, IconTest, PortraitTest (+2 more)

### Community 3 - "on"
Cohesion: 0.08
Nodes (23): secrets, uses, with, jobs, android, name, on, pull_request (+15 more)

### Community 4 - "Events.kt"
Cohesion: 0.16
Nodes (9): isUp(), Night, night(), NightKind, MIDNIGHT_SUN, NORMAL, POLAR_NIGHT, position() (+1 more)

### Community 5 - "SkyInteractionTest.kt"
Cohesion: 0.06
Nodes (9): Compass, OrientationFilter, multiply(), slerp(), turnBefore(), SkyScreen(), AstreTheme(), OrientationFilterTest (+1 more)

### Community 7 - "SkyPainter.kt"
Cohesion: 0.15
Nodes (3): haloPaint(), markBody(), textPaint()

### Community 8 - "Astre"
Cohesion: 0.25
Nodes (7): Astre, Build local, Choix simples, Les 4 secrets de signature, Première installation, Sources et licences, Étapes manuelles

### Community 9 - "Viewpoint"
Cohesion: 0.21
Nodes (4): Labels, shade(), SkyPainter, Viewpoint

### Community 11 - "Nouveautés d'Astre"
Cohesion: 0.40
Nodes (4): 0.1.0, 0.2.0, 0.3.0, Nouveautés d'Astre

### Community 15 - "build_assets.py"
Cohesion: 0.10
Nodes (16): build_cities(), build_constellations(), build_globes(), build_milky_way(), build_stars(), designation(), distance(), fill() (+8 more)

### Community 16 - "TimeArcPanel"
Cohesion: 0.16
Nodes (8): ArcCursor, ClockFace, ArcInks, ArcShape, drawNight(), PlayButton(), TimeArcPanel(), timeSlider()

### Community 20 - "Alerts.kt"
Cohesion: 0.11
Nodes (11): AlertReceiver, isHandled(), RefreshWorker, Verdict, verdict(), CLOUDY, DONE, OVER (+3 more)

### Community 21 - "Sky.kt"
Cohesion: 0.09
Nodes (10): SolarBody, JUPITER, MARS, MERCURY, MOON, NEPTUNE, SATURN, SUN (+2 more)

### Community 23 - "Target"
Cohesion: 0.16
Nodes (6): CloudLook, PortraitPainter, strip(), Portrait(), rememberPortraitPainter(), Header()

### Community 24 - "Sky"
Cohesion: 0.23
Nodes (7): highlights(), darkEnough(), watch(), Sky, direction(), project(), ViewpointTest

### Community 25 - "Showers.kt"
Cohesion: 0.19
Nodes (10): MoonGlare, NONE, SLIGHT, STRONG, showerOf(), ShowerPeak, solarLongitude(), whenSolarLongitude() (+2 more)

### Community 26 - "Locating"
Cohesion: 0.25
Nodes (13): coordinates(), Locating, FAILED, IDLE, REFUSED, SEARCHING, LocatingMessage(), MineButton() (+5 more)

### Community 31 - "Catalog"
Cohesion: 0.08
Nodes (20): Catalog, Constellation, blackbodyColor(), bolometricCorrection(), starRadius(), starTemperature(), eveningMonth(), kind() (+12 more)

### Community 33 - "Course"
Cohesion: 0.21
Nodes (7): Course, CurveCursor, CurveScale, drawCourse(), HeightCurve(), arcTint(), drawStation()

### Community 36 - "SkyState"
Cohesion: 0.12
Nodes (5): Bearing, lockAngle(), SkyState, draw(), GuideSight()

### Community 37 - "Words.kt"
Cohesion: 0.14
Nodes (17): altitudes(), latitudeToSee(), Standing, standing(), GONE, HIDDEN, NEVER, RISES (+9 more)

### Community 38 - "SkyContent"
Cohesion: 0.20
Nodes (16): Appearing(), bottomShade(), CardScaffold(), Covered, covers(), FollowButton(), Header(), overHandle() (+8 more)

### Community 39 - ".`levers, culminations et couchers conformes a JPL Horizons`"
Cohesion: 0.24
Nodes (7): body(), reference(), utc(), Worst, rad(), separation(), SkyTest

### Community 40 - "AlertsTest.kt"
Cohesion: 0.06
Nodes (4): download(), Refused, Sgp4Test, Case

### Community 41 - "Facts"
Cohesion: 0.18
Nodes (24): magnitudeText(), Target, Figure, Iss, Star, vivid(), vividColor(), home() (+16 more)

### Community 43 - "SkyState.kt"
Cohesion: 0.06
Nodes (20): announce(), passPicture(), issCourse(), cardinal(), constellationAt(), heading(), path(), Glimpse (+12 more)

### Community 44 - "Atmosphere"
Cohesion: 0.20
Nodes (4): Atmosphere, faintestMagnitude(), interpolate(), AtmosphereTest

### Community 45 - "star"
Cohesion: 0.25
Nodes (5): nextMoonPhase(), EventsTest, minutes(), star(), turn()

### Community 46 - "Online.kt"
Cohesion: 0.15
Nodes (3): parseClouds(), parseOrbit(), OnlineTest

### Community 47 - "bestSighting"
Cohesion: 0.39
Nodes (5): course(), bestSighting(), ofDate(), passage(), Sighting

### Community 48 - "MoonPhase"
Cohesion: 0.18
Nodes (10): MoonPhase, moonPhase(), FIRST_QUARTER, FULL, LAST_QUARTER, NEW, WANING_CRESCENT, WANING_GIBBOUS (+2 more)

### Community 49 - "tonight"
Cohesion: 0.17
Nodes (18): bests(), moonEvents(), NightEvent, Best, MoonRise, MoonSet, Outlook, outlook() (+10 more)

### Community 50 - "Online"
Cohesion: 0.25
Nodes (5): Alerts, nextAlert(), cloudsUrl(), Online, Architecture

### Community 52 - "SearchPanel"
Cohesion: 0.24
Nodes (11): NightTheme(), RedNightBars(), find(), Found, NothingFound(), SearchPanel(), SearchSheet(), suggest() (+3 more)

### Community 53 - "SkyMeshTest"
Cohesion: 0.18
Nodes (6): SkyMeshTest, Astre, Commandes, Délégation, graphify, Standards

### Community 54 - "TimeArc"
Cohesion: 0.22
Nodes (4): ArcMoon, TimeArc, timeArc(), TimeArcTest

### Community 55 - "Speed"
Cohesion: 0.40
Nodes (4): Speed, HOUR, MINUTE, MINUTES

### Community 57 - "TonightPage"
Cohesion: 0.26
Nodes (15): AlertChoice, Alerts(), Meteors(), Notice(), PageRow(), PassRow(), portholeColor(), Remark() (+7 more)

### Community 58 - "Clouds"
Cohesion: 0.24
Nodes (7): Clouds, drawLine(), drawNight(), drawVeil(), Frieze(), NightScale, skyTint()

### Community 59 - "SkyMesh"
Cohesion: 0.21
Nodes (4): Relief, Plane, SkyMesh, touchScore()

### Community 61 - "TonightWords.kt"
Cohesion: 0.27
Nodes (12): asHour(), hourOf(), local(), dates(), details(), eveningOf(), halfHour(), headline() (+4 more)

### Community 64 - "Shower"
Cohesion: 0.15
Nodes (13): Shower, DELTA_AQUARIIDS, DRACONIDS, ETA_AQUARIIDS, GEMINIDS, LEONIDS, LYRIDS, NORTHERN_TAURIDS (+5 more)

### Community 65 - ".search"
Cohesion: 0.29
Nodes (3): match(), typos(), CitiesTest

### Community 66 - "SkySearch"
Cohesion: 0.27
Nodes (5): fold(), foldStar(), SkySearch, Entry, SkySearchTest

### Community 69 - ".moveTo"
Cohesion: 0.25
Nodes (4): hills(), MissingPlaceArt(), sparkle(), moonPath()

### Community 70 - "BeadRow"
Cohesion: 0.35
Nodes (8): BeadRow(), MeteorArt(), PassDome(), Pearl(), StarMark(), SunMark(), brandPolygon(), brandStar()

### Community 77 - "Place"
Cohesion: 0.62
Nodes (3): Place, Cities, City

### Community 78 - "PassageKind"
Cohesion: 0.40
Nodes (5): Passage, PassageKind, ALWAYS_UP, NEVER_UP, RISES_AND_SETS

## Knowledge Gaps
- **68 isolated node(s):** `SEND`, `CLOUDY`, `OVER`, `DONE`, `VISIBLE` (+63 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 351 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **32 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `SkyState` connect `SkyState` to `TargetSheet.kt`, `Pilot`, `TargetScreenTest`, `SkyInteractionTest.kt`, `Viewpoint`, `TimeArcPanel`, `PlaceSheet.kt`, `SkyScreen.kt`, `Frieze.kt`, `Target`, `TimeArcPanel.kt`, `Catalog`, `MainActivity.kt`, `Course`, `.fiche`, `SkyContent`, `AlertsTest.kt`, `Facts`, `SkyState.kt`, `Online`, `SkyStateTest`, `SearchPanel`, `TimeArc`, `TonightPage`, `Clouds`, `SettingsStore`, `.moveTo`, `BeadRow`, `Ephemeris.kt`, `.page`?**
  _High betweenness centrality (0.162) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `SkyState` (e.g. with `Bearing` and `Ephemeris`) actually correct?**
  _`SkyState` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `SEND`, `CLOUDY`, `OVER` to the rest of the system?**
  _68 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `TargetSheet.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.08235294117647059 - nodes in this community are weakly interconnected._
- **Why does `Place` connect `Place` to `TargetScreenTest`, `Events.kt`, `SkyInteractionTest.kt`, `SkyPainter.kt`, `Viewpoint`, `PlaceSheet.kt`, `Sky.kt`, `Settings.kt`, `MainActivity.kt`, `SkyState`, `Words.kt`, `.`levers, culminations et couchers conformes a JPL Horizons``, `AlertsTest.kt`, `SkyState.kt`, `star`, `Online.kt`, `bestSighting`, `MoonPhase`, `tonight`, `Online`, `SkyStateTest`, `SkyMeshTest`, `TimeArc`, `PlacePanelTest.kt`, `.search`, `Locator.kt`, `SettingsStore`, `.moveTo`, `Ephemeris.kt`, `.of`, `nextShowers`, `.page`?**
  _High betweenness centrality (0.097) - this node is a cross-community bridge._
- **Are the 19 inferred relationships involving `Sky` (e.g. with `watch()` and `Glimpse`) actually correct?**
  _`Sky` has 19 INFERRED edges - model-reasoned connections that need verification._
- **Should `TargetScreenTest` be split into smaller, more focused modules?**
  _Cohesion score 0.10168350168350168 - nodes in this community are weakly interconnected._