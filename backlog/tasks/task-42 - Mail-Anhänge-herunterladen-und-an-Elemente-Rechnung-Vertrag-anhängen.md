---
id: TASK-42
title: Mail-Anhänge herunterladen und an Elemente (Rechnung, Vertrag) anhängen
status: Done
assignee: []
created_date: '2026-12-08T06:24:32Z'
updated_date: '2026-12-09T18:06:29Z'
labels:
  - v1
  - idee
dependencies: []
ordinal: 42000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Wunsch aus Schritt 4a2: Anhänge von E-Mails werden heruntergeladen und an daraus entstehende Elemente (Rechnung, Vertrag; V1.md Schritt 6) angehängt. Offen: Speicherort (Datenbank, Dateisystem, WebDAV), Größenlimit, Aufbewahrung, Anzeige/Download im Frontend. Voraussetzung: Elemente Rechnung/Vertrag (TASK-29). In 4a2 werden Anhänge ignoriert.
<!-- SECTION:DESCRIPTION:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Entscheidungen: nur PDF, PostgreSQL wie document, Dateigrenze des Mandanten; Zwischenspeicher am Eingang (Eigentümer INPUT), bei Rechnung/Vertrag umgehängt, sonst nach 14 Tagen (app.document.staging-retention) entfernt; Anzeige nur an Rechnung/Vertrag. Umgesetzt in source (EmailParser, SourceInputPublisher) und document.
<!-- SECTION:NOTES:END -->
