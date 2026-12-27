# Graph Report - Astre  (2026-12-27)

## Corpus Check
- 26 files · ~35,628 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 21 file(s) not represented in the graph (top: .xml 6, .csv 6, (none) 2)
- WARNING: 21 of 54 files seen (39%) have no supported extractor and are missing from this graph entirely. It may look complete while representing only part of the codebase.

## Summary
- 340 nodes · 591 edges · 19 communities (11 shown, 8 thin omitted)
- Extraction: 88% EXTRACTED · 12% INFERRED · 0% AMBIGUOUS · INFERRED: 70 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `3eff0397`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- HomeScreen.kt
- Events.kt
- Capture.kt
- on
- Sky
- Theme.kt
- Type.kt
- SkyTest.kt
- Astre
- Astre
- Nouveautés d'Astre
- build_assets.py
- Catalog
- SolarBody
- MoonPhase

## God Nodes (most connected - your core abstractions)
1. `Catalog` - 16 edges
2. `Sky` - 15 edges
3. `bestSighting()` - 14 edges
4. `SolarBody` - 13 edges
5. `night()` - 12 edges
6. `MoonPhase` - 11 edges
7. `EventsTest` - 11 edges
8. `passage()` - 10 edges
9. `Place` - 9 edges
10. `reference()` - 9 edges

## Surprising Connections (you probably didn't know these)
- `Catalog` --calls--> `blackbodyColor()`  [INFERRED]
  app/src/main/kotlin/com/karelisio/astre/astro/Catalog.kt → app/src/main/kotlin/com/karelisio/astre/astro/StarColor.kt
- `Catalog` --calls--> `starTemperature()`  [INFERRED]
  app/src/main/kotlin/com/karelisio/astre/astro/Catalog.kt → app/src/main/kotlin/com/karelisio/astre/astro/StarColor.kt
- `passage()` --references--> `SolarBody`  [EXTRACTED]
  app/src/main/kotlin/com/karelisio/astre/astro/Events.kt → app/src/main/kotlin/com/karelisio/astre/astro/Sky.kt
- `Night` --references--> `Place`  [EXTRACTED]
  app/src/main/kotlin/com/karelisio/astre/astro/Events.kt → app/src/main/kotlin/com/karelisio/astre/astro/Sky.kt
- `bestSighting()` --references--> `SolarBody`  [EXTRACTED]
  app/src/main/kotlin/com/karelisio/astre/astro/Events.kt → app/src/main/kotlin/com/karelisio/astre/astro/Sky.kt

## Import Cycles
- None detected.

## Communities (19 total, 8 thin omitted)

### Community 0 - "HomeScreen.kt"
Cohesion: 0.05
Nodes (5): drawOrbit(), HomeScreen(), Sky, starPath(), IconTest

### Community 1 - "Events.kt"
Cohesion: 0.06
Nodes (17): bestSighting(), darkEnough(), isUp(), Night, NightKind, MIDNIGHT_SUN, NORMAL, POLAR_NIGHT (+9 more)

### Community 3 - "on"
Cohesion: 0.08
Nodes (23): secrets, uses, with, jobs, android, name, on, pull_request (+15 more)

### Community 4 - "Sky"
Cohesion: 0.13
Nodes (16): moonPhase(), night(), passage(), Place, Sky, EventsTest, minutes(), body() (+8 more)

### Community 7 - "SkyTest.kt"
Cohesion: 0.09
Nodes (5): describeDirection(), blackbodyColor(), bolometricCorrection(), starRadius(), CatalogTest

### Community 8 - "Astre"
Cohesion: 0.25
Nodes (7): Astre, Build local, Choix simples, Les 4 secrets de signature, Première installation, Sources et licences, Étapes manuelles

### Community 9 - "Astre"
Cohesion: 0.29
Nodes (6): Architecture, Astre, Commandes, Délégation, graphify, Standards

### Community 15 - "build_assets.py"
Cohesion: 0.13
Nodes (11): build_constellations(), build_milky_way(), build_stars(), designation(), fill(), main(), moved(), noise() (+3 more)

### Community 16 - "Catalog"
Cohesion: 0.20
Nodes (3): Catalog, Constellation, starTemperature()

### Community 17 - "SolarBody"
Cohesion: 0.18
Nodes (10): SolarBody, JUPITER, MARS, MERCURY, MOON, NEPTUNE, SATURN, SUN (+2 more)

### Community 18 - "MoonPhase"
Cohesion: 0.20
Nodes (10): MoonPhase, FIRST_QUARTER, FULL, LAST_QUARTER, NEW, WANING_CRESCENT, WANING_GIBBOUS, WAXING_CRESCENT (+2 more)

## Knowledge Gaps
- **23 isolated node(s):** `RISES_AND_SETS`, `ALWAYS_UP`, `NEVER_UP`, `NORMAL`, `MIDNIGHT_SUN` (+18 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 141 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **8 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Catalog` connect `Catalog` to `Events.kt`, `Sky`, `SkyTest.kt`?**
  _High betweenness centrality (0.049) - this node is a cross-community bridge._
- **Are the 4 inferred relationships involving `Catalog` (e.g. with `blackbodyColor()` and `starTemperature()`) actually correct?**
  _`Catalog` has 4 INFERRED edges - model-reasoned connections that need verification._
- **What connects `RISES_AND_SETS`, `ALWAYS_UP`, `NEVER_UP` to the rest of the system?**
  _23 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `HomeScreen.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.05102040816326531 - nodes in this community are weakly interconnected._
- **Why does `SolarBody` connect `SolarBody` to `Events.kt`, `Sky`?**
  _High betweenness centrality (0.042) - this node is a cross-community bridge._
- **Are the 8 inferred relationships involving `Sky` (e.g. with `.`phases de la Lune conformes a JPL Horizons`()` and `.`un astre est leve exactement entre son lever et son coucher`()`) actually correct?**
  _`Sky` has 8 INFERRED edges - model-reasoned connections that need verification._
- **Should `Events.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.06259426847662142 - nodes in this community are weakly interconnected._