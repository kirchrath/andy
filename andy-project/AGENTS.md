# andy-project (Projekte)

Projekte sind ein Querschnittsthema (`andy-project`, `andy-core` und alle Element-Services). Die Regeln stehen hier.
Allgemeine Arbeitsregeln: [../AGENTS.md](../AGENTS.md), Betrieb und API: [README.md](README.md).

## Projekte

`andy-project` verwaltet `Project(name, nameKey, description, status, area)` mit Status
`PROPOSED`, `ACTIVE`, `ARCHIVED`, `REJECTED`; nie gelöscht, Name je Bereich eindeutig (ohne Beachtung der Schreibweise,
abgelehnte zählen nicht). Ein Element hat höchstens ein Projekt **seines Bereichs** (`projectId` in Event und `data`).
Gesetzt wird es bei der Schnelleingabe (`ManualInputDataDto.projectId`, Vorrang), durch die KI (`ProjectAssigner` in
`andy-core`, eine Entscheidung je Eingabe; Projektnamen gehen nur an den KI-Anbieter des Bereichs) oder am Element
(`PUT` mit `projectId`, zählt als Bearbeitung; bei Warnungen `PUT /alerts/{id}/project`). Neuere Core-Versionen
überschreiben ein Projekt nur bei unbearbeiteten Elementen (Warnungen: nie). Schlägt die KI ein neues Projekt vor, trägt
`andy-core` es sofort in seine Kopie ein und veröffentlicht `ProjectProposalEventDto` auf `andy_core_project`
(die ID gilt auch in `andy-project`); gibt es den Namen schon, wird das bestehende Projekt genommen, sonst speichert
`andy-project` den Vorschlag als `REJECTED`. `andy-core` und alle Element-Services halten eine Kopie der Projekte
(`ProjectProjection`, Version aus dem Event); Element-Services lehnen ein unbekanntes, fremdes oder nicht aktives
Projekt bei Änderungen mit `400` ab (das bereits gesetzte bleibt erlaubt) und entfernen ein abgelehntes Projekt
von ihren Elementen (ohne `edited`; archivierte bleiben). Die Listen filtern per `?project=`.
