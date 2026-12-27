# Graph Report - Astre  (2026-12-27)

## Corpus Check
- 76 files · ~81,592 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 32 file(s) not represented in the graph (top: .xml 16, .csv 6, (none) 2)
- WARNING: 32 of 119 files seen (27%) have no supported extractor and are missing from this graph entirely. It may look complete while representing only part of the codebase.

## Summary
- 1186 nodes · 3404 edges · 57 communities (27 shown, 30 thin omitted)
- Extraction: 93% EXTRACTED · 7% INFERRED · 0% AMBIGUOUS · INFERRED: 243 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `44600c9a`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- TargetSheet.kt
- ViewpointTest.kt
- TargetScreenTest
- on
- Events.kt
- Type.kt
- SkyPainter.kt
- Astre
- Sky
- Nouveautés d'Astre
- build_assets.py
- TimeArcPanel
- TimeArcPanel.kt
- CalibrationCard.kt
- Target
- OrientationFilterTest
- SolarBody
- Place
- RedNight.kt
- Settings.kt
- Sky
- MainActivity.kt
- Course
- Theme.kt
- SkyScreen
- SkyState
- SkyInteractionTest
- SkyContent
- .`levers, culminations et couchers conformes a JPL Horizons`
- instant
- Facts
- SkyState.kt
- Atmosphere
- star
- pi
- bestSighting
- MoonPhase
- CatalogTest
- SkyStateTest
- SearchPanel
- GuideSight
- Speed

## God Nodes (most connected - your core abstractions)
1. `SkyState` - 93 edges
2. `Sky` - 65 edges
3. `Target` - 48 edges
4. `Place` - 44 edges
5. `Catalog` - 35 edges
6. `PortraitPainter` - 35 edges
7. `Viewpoint` - 33 edges
8. `SkyPainter` - 31 edges
9. `SolarBody` - 30 edges
10. `SkyContent()` - 29 edges

## Surprising Connections (you probably didn't know these)
- `Architecture` --references--> `Course`  [INFERRED]
  CLAUDE.md → app/src/main/kotlin/com/karelisio/astre/astro/Course.kt
- `Architecture` --references--> `Target`  [INFERRED]
  CLAUDE.md → app/src/main/kotlin/com/karelisio/astre/astro/Target.kt
- `Architecture` --references--> `Pilot`  [INFERRED]
  CLAUDE.md → app/src/main/kotlin/com/karelisio/astre/sky/Pilot.kt
- `Architecture` --references--> `PortraitPainter`  [INFERRED]
  CLAUDE.md → app/src/main/kotlin/com/karelisio/astre/sky/Portrait.kt
- `Architecture` --references--> `SkyMesh`  [INFERRED]
  CLAUDE.md → app/src/main/kotlin/com/karelisio/astre/sky/SkyMesh.kt

## Import Cycles
- None detected.

## Communities (57 total, 30 thin omitted)

### Community 1 - "ViewpointTest.kt"
Cohesion: 0.11
Nodes (9): turn(), Pilot, multiply(), slerp(), turnBefore(), BearingTest, direction(), project() (+1 more)

### Community 2 - "TargetScreenTest"
Cohesion: 0.09
Nodes (10): CaptureTest, Variant, DARK, LARGE, LIGHT, RED, IconTest, PortraitTest (+2 more)

### Community 3 - "on"
Cohesion: 0.08
Nodes (23): secrets, uses, with, jobs, android, name, on, pull_request (+15 more)

### Community 4 - "Events.kt"
Cohesion: 0.16
Nodes (9): isUp(), Night, night(), NightKind, MIDNIGHT_SUN, NORMAL, POLAR_NIGHT, position() (+1 more)

### Community 7 - "SkyPainter.kt"
Cohesion: 0.18
Nodes (3): CloudLook, strip(), textPaint()

### Community 8 - "Astre"
Cohesion: 0.25
Nodes (7): Astre, Build local, Choix simples, Les 4 secrets de signature, Première installation, Sources et licences, Étapes manuelles

### Community 9 - "Sky"
Cohesion: 0.06
Nodes (18): faintestMagnitude(), Ephemeris, floatShader(), Labels, Relief, Plane, SkyMesh, touchScore() (+10 more)

### Community 11 - "Nouveautés d'Astre"
Cohesion: 0.40
Nodes (4): 0.1.0, 0.2.0, 0.3.0, Nouveautés d'Astre

### Community 15 - "build_assets.py"
Cohesion: 0.09
Nodes (16): build_cities(), build_constellations(), build_globes(), build_milky_way(), build_stars(), designation(), distance(), fill() (+8 more)

### Community 16 - "TimeArcPanel"
Cohesion: 0.09
Nodes (15): TimeArc, timeArc(), ArcCursor, ClockFace, ArcInks, ArcShape, arcTint(), asHour() (+7 more)

### Community 23 - "Target"
Cohesion: 0.14
Nodes (11): magnitudeText(), Target, Figure, Star, PortraitPainter, Halos, vivid(), vividColor() (+3 more)

### Community 25 - "SolarBody"
Cohesion: 0.18
Nodes (11): SolarBody, JUPITER, MARS, MERCURY, MOON, NEPTUNE, SATURN, SUN (+3 more)

### Community 26 - "Place"
Cohesion: 0.06
Nodes (27): Place, Cities, City, fold(), match(), typos(), current(), locate() (+19 more)

### Community 31 - "Sky"
Cohesion: 0.05
Nodes (39): Catalog, Constellation, altitudes(), course(), highlights(), latitudeToSee(), Standing, standing() (+31 more)

### Community 33 - "Course"
Cohesion: 0.17
Nodes (9): Course, CurveCursor, CurveScale, drawCourse(), HeightCurve(), hills(), MissingPlaceArt(), sparkle() (+1 more)

### Community 34 - "Theme.kt"
Cohesion: 0.14
Nodes (5): NightTheme(), RedNightBars(), DateDialog(), AstreTheme(), OverSkyTheme()

### Community 36 - "SkyState"
Cohesion: 0.17
Nodes (4): Bearing, SkyState, Moment(), Architecture

### Community 38 - "SkyContent"
Cohesion: 0.21
Nodes (15): Appearing(), bottomShade(), CardScaffold(), Covered, covers(), FollowButton(), Header(), overHandle() (+7 more)

### Community 39 - ".`levers, culminations et couchers conformes a JPL Horizons`"
Cohesion: 0.32
Nodes (7): body(), reference(), utc(), Worst, rad(), separation(), SkyTest

### Community 41 - "Facts"
Cohesion: 0.32
Nodes (13): Brightness(), cascade(), explanation(), Facts(), FigureFacts(), Hero(), MoonFacts(), Night() (+5 more)

### Community 44 - "Atmosphere"
Cohesion: 0.25
Nodes (3): Atmosphere, interpolate(), AtmosphereTest

### Community 45 - "star"
Cohesion: 0.28
Nodes (4): EventsTest, minutes(), star(), turn()

### Community 47 - "bestSighting"
Cohesion: 0.21
Nodes (9): bestSighting(), ofDate(), Passage, passage(), PassageKind, ALWAYS_UP, NEVER_UP, RISES_AND_SETS (+1 more)

### Community 48 - "MoonPhase"
Cohesion: 0.18
Nodes (11): MoonPhase, moonPhase(), FIRST_QUARTER, FULL, LAST_QUARTER, NEW, WANING_CRESCENT, WANING_GIBBOUS (+3 more)

### Community 52 - "SearchPanel"
Cohesion: 0.43
Nodes (7): brandStar(), NothingFound(), SearchPanel(), SearchSheet(), suggest(), SuggestionGrid(), Suggestions

### Community 54 - "GuideSight"
Cohesion: 0.33
Nodes (3): lockAngle(), draw(), GuideSight()

### Community 55 - "Speed"
Cohesion: 0.40
Nodes (4): Speed, HOUR, MINUTE, MINUTES

## Knowledge Gaps
- **42 isolated node(s):** `VISIBLE`, `TOO_BRIGHT`, `RISES`, `GONE`, `HIDDEN` (+37 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 286 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **30 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `SkyState` connect `SkyState` to `TargetSheet.kt`, `ViewpointTest.kt`, `TargetScreenTest`, `SkyInteractionTest.kt`, `Sky`, `TimeArcPanel`, `TimeArcPanel.kt`, `PlaceSheet.kt`, `SkyScreen.kt`, `Target`, `HeightCurve.kt`, `Settings.kt`, `Sky`, `MainActivity.kt`, `Course`, `Theme.kt`, `SkyScreen`, `SkyInteractionTest`, `SkyContent`, `Facts`, `SkyState.kt`, `TargetScreenTest.kt`, `SkyStateTest`, `SearchPanel`, `GuideSight`?**
  _High betweenness centrality (0.181) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `SkyState` (e.g. with `Bearing` and `Ephemeris`) actually correct?**
  _`SkyState` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `VISIBLE`, `TOO_BRIGHT`, `RISES` to the rest of the system?**
  _42 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `TargetSheet.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.07179487179487179 - nodes in this community are weakly interconnected._
- **Why does `Sky` connect `Sky` to `TargetSheet.kt`, `ViewpointTest.kt`, `TargetScreenTest`, `SkyInteractionTest.kt`, `SkyPainter.kt`, `Sky`, `PlaceSheet.kt`, `Sky.kt`, `Target`, `SkyInteractionTest`, `.`levers, culminations et couchers conformes a JPL Horizons``, `instant`, `abs`, `star`, `bestSighting`, `MoonPhase`, `SearchPanel`?**
  _High betweenness centrality (0.070) - this node is a cross-community bridge._
- **Are the 14 inferred relationships involving `Sky` (e.g. with `.moonOfNight()` and `.`phases de la Lune conformes a JPL Horizons`()`) actually correct?**
  _`Sky` has 14 INFERRED edges - model-reasoned connections that need verification._
- **Should `ViewpointTest.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.10569105691056911 - nodes in this community are weakly interconnected._