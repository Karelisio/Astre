# Graph Report - Astre  (2026-12-27)

## Corpus Check
- 16 files · ~5,365 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 14 file(s) not represented in the graph (top: .xml 6, (none) 2, .properties 2)

## Summary
- 151 nodes · 177 edges · 15 communities (5 shown, 10 thin omitted)
- Extraction: 99% EXTRACTED · 1% INFERRED · 0% AMBIGUOUS · INFERRED: 1 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `858f6522`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- HomeScreen.kt
- IconTest.kt
- Capture.kt
- on
- MainActivity.kt
- Theme.kt
- Type.kt
- secrets
- Astre
- Astre
- Nouveautés d'Astre

## God Nodes (most connected - your core abstractions)
1. `HomeScreen()` - 8 edges
2. `CaptureTest` - 8 edges
3. `AstreTheme()` - 7 edges
4. `on` - 5 edges
5. `secrets` - 5 edges
6. `permissions` - 4 edges
7. `android` - 4 edges
8. `drawOrbit()` - 4 edges
9. `with` - 3 edges
10. `MainActivity` - 3 edges

## Surprising Connections (you probably didn't know these)
- `IconTest` --inherits--> `CaptureTest`  [EXTRACTED]
  app/src/test/kotlin/com/karelisio/astre/IconTest.kt → app/src/test/kotlin/com/karelisio/astre/Capture.kt
- `HomeScreenTest` --inherits--> `CaptureTest`  [EXTRACTED]
  app/src/test/kotlin/com/karelisio/astre/HomeScreenTest.kt → app/src/test/kotlin/com/karelisio/astre/Capture.kt

## Import Cycles
- None detected.

## Communities (15 total, 10 thin omitted)

### Community 0 - "HomeScreen.kt"
Cohesion: 0.08
Nodes (3): drawOrbit(), HomeScreen(), starPath()

### Community 3 - "on"
Cohesion: 0.14
Nodes (13): jobs, name, on, pull_request, push, schedule, workflow_dispatch, permissions (+5 more)

### Community 7 - "secrets"
Cohesion: 0.20
Nodes (10): secrets, uses, with, android, key-alias, key-password, keystore-base64, keystore-password (+2 more)

### Community 8 - "Astre"
Cohesion: 0.25
Nodes (7): Astre, Build local, Choix simples, Les 4 secrets de signature, Première installation, Sources et licences, Étapes manuelles

### Community 9 - "Astre"
Cohesion: 0.29
Nodes (6): Architecture, Astre, Commandes, Délégation, graphify, Standards

## Knowledge Gaps
- **10 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `AstreTheme()` connect `Theme.kt` to `Capture.kt`, `MainActivity.kt`?**
  _High betweenness centrality (0.073) - this node is a cross-community bridge._
- **Should `HomeScreen.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.07741935483870968 - nodes in this community are weakly interconnected._
- **Why does `HomeScreen()` connect `HomeScreen.kt` to `Capture.kt`, `MainActivity.kt`?**
  _High betweenness centrality (0.062) - this node is a cross-community bridge._
- **Should `IconTest.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.125 - nodes in this community are weakly interconnected._
- **Why does `CaptureTest` connect `Capture.kt` to `IconTest.kt`?**
  _High betweenness centrality (0.021) - this node is a cross-community bridge._
- **Should `on` be split into smaller, more focused modules?**
  _Cohesion score 0.14285714285714285 - nodes in this community are weakly interconnected._