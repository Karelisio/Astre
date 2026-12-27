# Graph Report - Astre  (2026-12-27)

## Corpus Check
- 45 files · ~48,908 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 22 file(s) not represented in the graph (top: .xml 7, .csv 6, (none) 2)
- WARNING: 22 of 74 files seen (30%) have no supported extractor and are missing from this graph entirely. It may look complete while representing only part of the codebase.

## Summary
- 607 nodes · 1301 edges · 31 communities (18 shown, 13 thin omitted)
- Extraction: 92% EXTRACTED · 8% INFERRED · 0% AMBIGUOUS · INFERRED: 109 edges (avg confidence: 0.86)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `5c84243d`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- IconTest.kt
- Events.kt
- Capture.kt
- on
- Sky
- SkyInteractionTest.kt
- Type.kt
- SkyPainter.kt
- Astre
- Pilot
- Nouveautés d'Astre
- build_assets.py
- Sky
- SolarBody
- MoonPhase
- SkyTest.kt
- SkyState
- CalibrationCard.kt
- OrientationFilterTest
- Place
- bestSighting
- PassageKind

## God Nodes (most connected - your core abstractions)
1. `Sky` - 32 edges
2. `Viewpoint` - 27 edges
3. `SkyPainter` - 26 edges
4. `SkyState` - 24 edges
5. `Catalog` - 20 edges
6. `SolarBody` - 17 edges
7. `Compass` - 16 edges
8. `SkyAssets` - 16 edges
9. `SkyScreen()` - 16 edges
10. `Place` - 15 edges

## Surprising Connections (you probably didn't know these)
- `Architecture` --references--> `Pilot`  [INFERRED]
  CLAUDE.md → app/src/main/kotlin/com/karelisio/astre/sky/Pilot.kt
- `Architecture` --references--> `SkyState`  [INFERRED]
  CLAUDE.md → app/src/main/kotlin/com/karelisio/astre/sky/SkyState.kt
- `Standards` --references--> `SkyMeshTest`  [INFERRED]
  CLAUDE.md → app/src/test/kotlin/com/karelisio/astre/sky/SkyMeshTest.kt
- `Architecture` --references--> `SkyMesh`  [INFERRED]
  CLAUDE.md → app/src/main/kotlin/com/karelisio/astre/sky/SkyMesh.kt
- `Architecture` --references--> `SkyPainter`  [INFERRED]
  CLAUDE.md → app/src/main/kotlin/com/karelisio/astre/sky/SkyPainter.kt

## Import Cycles
- None detected.

## Communities (31 total, 13 thin omitted)

### Community 1 - "Events.kt"
Cohesion: 0.21
Nodes (4): isUp(), night(), position(), sunCrossing()

### Community 2 - "Capture.kt"
Cohesion: 0.15
Nodes (6): CaptureTest, Variant, DARK, LARGE, LIGHT, RED

### Community 3 - "on"
Cohesion: 0.08
Nodes (23): secrets, uses, with, jobs, android, name, on, pull_request (+15 more)

### Community 4 - "Sky"
Cohesion: 0.18
Nodes (11): EventsTest, minutes(), body(), reference(), star(), utc(), Worst, rad() (+3 more)

### Community 5 - "SkyInteractionTest.kt"
Cohesion: 0.05
Nodes (8): MainActivity, Compass, multiply(), slerp(), turnBefore(), SkyScreen(), AstreTheme(), SkyInteractionTest

### Community 7 - "SkyPainter.kt"
Cohesion: 0.06
Nodes (8): Catalog, Constellation, blackbodyColor(), bolometricCorrection(), starRadius(), starTemperature(), SkyAssets, CatalogTest

### Community 8 - "Astre"
Cohesion: 0.25
Nodes (7): Astre, Build local, Choix simples, Les 4 secrets de signature, Première installation, Sources et licences, Étapes manuelles

### Community 9 - "Pilot"
Cohesion: 0.10
Nodes (10): Pilot, SkyMeshTest, direction(), project(), ViewpointTest, Astre, Commandes, Délégation (+2 more)

### Community 11 - "Nouveautés d'Astre"
Cohesion: 0.50
Nodes (3): 0.1.0, 0.2.0, Nouveautés d'Astre

### Community 15 - "build_assets.py"
Cohesion: 0.09
Nodes (13): Relief, Plane, build_constellations(), build_milky_way(), build_stars(), designation(), fill(), main() (+5 more)

### Community 16 - "Sky"
Cohesion: 0.13
Nodes (8): Sky, Ephemeris, floatShader(), Labels, SkyMesh, SkyPainter, Viewpoint, Architecture

### Community 17 - "SolarBody"
Cohesion: 0.18
Nodes (10): SolarBody, JUPITER, MARS, MERCURY, MOON, NEPTUNE, SATURN, SUN (+2 more)

### Community 18 - "MoonPhase"
Cohesion: 0.20
Nodes (10): MoonPhase, FIRST_QUARTER, FULL, LAST_QUARTER, NEW, WANING_CRESCENT, WANING_GIBBOUS, WAXING_CRESCENT (+2 more)

### Community 20 - "SkyTest.kt"
Cohesion: 0.10
Nodes (4): Atmosphere, faintestMagnitude(), interpolate(), AtmosphereTest

### Community 21 - "SkyState"
Cohesion: 0.14
Nodes (7): constellationAt(), describeDirection(), Aim, SkyState, SkyContent(), skyGestures(), SkyScreenTest

### Community 26 - "Place"
Cohesion: 0.25
Nodes (7): moonPhase(), Night, NightKind, MIDNIGHT_SUN, NORMAL, POLAR_NIGHT, Place

### Community 27 - "bestSighting"
Cohesion: 0.36
Nodes (5): bestSighting(), darkEnough(), ofDate(), passage(), Sighting

### Community 28 - "PassageKind"
Cohesion: 0.40
Nodes (5): Passage, PassageKind, ALWAYS_UP, NEVER_UP, RISES_AND_SETS

## Knowledge Gaps
- **27 isolated node(s):** `LIGHT`, `DARK`, `RED`, `LARGE`, `MIDNIGHT_SUN` (+22 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 211 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **13 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `SkyState` connect `SkyState` to `SkyInteractionTest.kt`, `SkyPainter.kt`, `Pilot`, `Sky`, `SkyScreen.kt`, `Place`?**
  _High betweenness centrality (0.104) - this node is a cross-community bridge._
- **Are the 8 inferred relationships involving `Sky` (e.g. with `.`phases de la Lune conformes a JPL Horizons`()` and `.`un astre est leve exactement entre son lever et son coucher`()`) actually correct?**
  _`Sky` has 8 INFERRED edges - model-reasoned connections that need verification._
- **What connects `LIGHT`, `DARK`, `RED` to the rest of the system?**
  _27 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `IconTest.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.14285714285714285 - nodes in this community are weakly interconnected._
- **Why does `SkyAssets` connect `SkyPainter.kt` to `SkyInteractionTest.kt`, `build_assets.py`, `Sky`, `SkyTest.kt`, `SkyState`?**
  _High betweenness centrality (0.072) - this node is a cross-community bridge._
- **Are the 4 inferred relationships involving `Viewpoint` (e.g. with `SkyState` and `SkyMeshTest`) actually correct?**
  _`Viewpoint` has 4 INFERRED edges - model-reasoned connections that need verification._
- **Should `on` be split into smaller, more focused modules?**
  _Cohesion score 0.08333333333333333 - nodes in this community are weakly interconnected._