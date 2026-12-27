# Graph Report - Astre  (2026-12-27)

## Corpus Check
- 59 files · ~62,567 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 32 file(s) not represented in the graph (top: .xml 16, .csv 6, (none) 2)
- WARNING: 32 of 99 files seen (32%) have no supported extractor and are missing from this graph entirely. It may look complete while representing only part of the codebase.

## Summary
- 923 nodes · 2187 edges · 40 communities (18 shown, 22 thin omitted)
- Extraction: 93% EXTRACTED · 7% INFERRED · 0% AMBIGUOUS · INFERRED: 151 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `ccdde579`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- IconTest.kt
- TimeArc
- SkyScreenTest
- on
- Events.kt
- Type.kt
- SkyPainter.kt
- Astre
- Sky
- Nouveautés d'Astre
- build_assets.py
- SkyState
- TimeArcPanel.kt
- MissingPlaceArt.kt
- Sky.kt
- CalibrationCard.kt
- PlacePanelTest.kt
- OrientationFilterTest
- SolarBody
- Place
- ArcCursor.kt
- RedNight.kt
- Settings.kt
- Catalog
- Locating
- Theme.kt
- SkyScreen
- .onCreate
- SkyInteractionTest
- Ephemeris.kt
- ClockFace

## God Nodes (most connected - your core abstractions)
1. `SkyState` - 46 edges
2. `Place` - 39 edges
3. `Sky` - 35 edges
4. `SkyPainter` - 28 edges
5. `Viewpoint` - 28 edges
6. `SkyScreen()` - 21 edges
7. `Catalog` - 20 edges
8. `SkyContent()` - 18 edges
9. `SkyAssets` - 18 edges
10. `SkyScreenTest` - 18 edges

## Surprising Connections (you probably didn't know these)
- `Architecture` --references--> `SkyState`  [INFERRED]
  CLAUDE.md → app/src/main/kotlin/com/karelisio/astre/sky/SkyState.kt
- `Architecture` --references--> `SettingsStore`  [INFERRED]
  CLAUDE.md → app/src/main/kotlin/com/karelisio/astre/data/Settings.kt
- `Standards` --references--> `SkyMeshTest`  [INFERRED]
  CLAUDE.md → app/src/test/kotlin/com/karelisio/astre/sky/SkyMeshTest.kt
- `Architecture` --references--> `SkyPainter`  [INFERRED]
  CLAUDE.md → app/src/main/kotlin/com/karelisio/astre/sky/SkyPainter.kt
- `Architecture` --references--> `Pilot`  [INFERRED]
  CLAUDE.md → app/src/main/kotlin/com/karelisio/astre/sky/Pilot.kt

## Import Cycles
- None detected.

## Communities (40 total, 22 thin omitted)

### Community 1 - "TimeArc"
Cohesion: 0.26
Nodes (3): TimeArc, timeArc(), TimeArcTest

### Community 2 - "SkyScreenTest"
Cohesion: 0.11
Nodes (7): CaptureTest, Variant, DARK, LARGE, LIGHT, RED, SkyScreenTest

### Community 3 - "on"
Cohesion: 0.08
Nodes (23): secrets, uses, with, jobs, android, name, on, pull_request (+15 more)

### Community 4 - "Events.kt"
Cohesion: 0.05
Nodes (40): bestSighting(), darkEnough(), isUp(), MoonPhase, FIRST_QUARTER, FULL, LAST_QUARTER, NEW (+32 more)

### Community 8 - "Astre"
Cohesion: 0.25
Nodes (7): Astre, Build local, Choix simples, Les 4 secrets de signature, Première installation, Sources et licences, Étapes manuelles

### Community 9 - "Sky"
Cohesion: 0.06
Nodes (20): Sky, ArcMoon, Labels, Pilot, turnBefore(), Relief, Plane, SkyMesh (+12 more)

### Community 11 - "Nouveautés d'Astre"
Cohesion: 0.50
Nodes (3): 0.1.0, 0.2.0, Nouveautés d'Astre

### Community 15 - "build_assets.py"
Cohesion: 0.10
Nodes (13): build_cities(), build_constellations(), build_milky_way(), build_stars(), designation(), distance(), fill(), main() (+5 more)

### Community 16 - "SkyState"
Cohesion: 0.09
Nodes (23): SkyState, Appearing(), bottomShade(), Covered, covers(), DateDialog(), Header(), PlaceButton() (+15 more)

### Community 17 - "TimeArcPanel.kt"
Cohesion: 0.05
Nodes (5): arcTint(), Speed, HOUR, MINUTE, MINUTES

### Community 20 - "MissingPlaceArt.kt"
Cohesion: 0.08
Nodes (6): Atmosphere, hills(), MissingPlaceArt(), sparkle(), moonPath(), AtmosphereTest

### Community 21 - "Sky.kt"
Cohesion: 0.06
Nodes (5): constellationAt(), describeDirection(), faintestMagnitude(), interpolate(), Aim

### Community 24 - "OrientationFilterTest"
Cohesion: 0.21
Nodes (4): OrientationFilter, multiply(), slerp(), OrientationFilterTest

### Community 25 - "SolarBody"
Cohesion: 0.18
Nodes (10): SolarBody, JUPITER, MARS, MERCURY, MOON, NEPTUNE, SATURN, SUN (+2 more)

### Community 26 - "Place"
Cohesion: 0.11
Nodes (10): moonPhase(), Place, Cities, City, fold(), match(), typos(), current() (+2 more)

### Community 28 - "RedNight.kt"
Cohesion: 0.12
Nodes (4): NightTheme(), reddened(), RedNightBars(), AstreTheme()

### Community 31 - "Catalog"
Cohesion: 0.12
Nodes (8): Catalog, Constellation, blackbodyColor(), bolometricCorrection(), starRadius(), starTemperature(), SkyAssets, CatalogTest

### Community 33 - "Locating"
Cohesion: 0.26
Nodes (12): coordinates(), Locating, FAILED, IDLE, REFUSED, SEARCHING, LocatingMessage(), MineButton() (+4 more)

## Knowledge Gaps
- **34 isolated node(s):** `IDLE`, `SEARCHING`, `REFUSED`, `FAILED`, `HOUR` (+29 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 283 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **22 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `SkyState` connect `SkyState` to `TimeArc`, `SkyScreenTest`, `SkyInteractionTest.kt`, `Sky`, `TimeArcPanel.kt`, `SkyScreen.kt`, `MissingPlaceArt.kt`, `Sky.kt`, `ArcCursor.kt`, `Settings.kt`, `Catalog`, `MainActivity.kt`, `SkyScreen`, `SkyInteractionTest`, `Ephemeris.kt`, `ClockFace`?**
  _High betweenness centrality (0.127) - this node is a cross-community bridge._
- **Are the 5 inferred relationships involving `SkyState` (e.g. with `Ephemeris` and `Pilot`) actually correct?**
  _`SkyState` has 5 INFERRED edges - model-reasoned connections that need verification._
- **What connects `IDLE`, `SEARCHING`, `REFUSED` to the rest of the system?**
  _34 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `IconTest.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.11764705882352941 - nodes in this community are weakly interconnected._
- **Why does `Place` connect `Place` to `TimeArc`, `SkyScreenTest`, `Events.kt`, `SkyPainter.kt`, `Sky`, `SkyState`, `PlaceSheet.kt`, `MissingPlaceArt.kt`, `Sky.kt`, `PlacePanelTest.kt`, `Settings.kt`, `MainActivity.kt`, `SkyScreen`, `Ephemeris.kt`?**
  _High betweenness centrality (0.118) - this node is a cross-community bridge._
- **Are the 3 inferred relationships involving `Place` (e.g. with `EventsTest.kt` and `.`un astre est leve exactement entre son lever et son coucher`()`) actually correct?**
  _`Place` has 3 INFERRED edges - model-reasoned connections that need verification._
- **Should `SkyScreenTest` be split into smaller, more focused modules?**
  _Cohesion score 0.10685249709639953 - nodes in this community are weakly interconnected._