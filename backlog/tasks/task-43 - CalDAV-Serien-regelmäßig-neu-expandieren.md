---
id: TASK-43
title: 'CalDAV: Serien regelmäßig neu expandieren'
status: Done
assignee: []
created_date: '2026-12-08T07:34:21Z'
updated_date: '2026-12-09T18:57:45Z'
labels:
  - v1
  - idee
dependencies: []
ordinal: 43000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Aus 4b: Serientermine werden bei jeder Änderung des Eintrags bis 12 Monate ab dem Abruf expandiert; ohne Änderung entstehen später keine neuen Instanzen. Idee: regelmäßig (z. B. täglich) eine vollständige Neu-Synchronisation oder Re-Expansion der Serien. Siehe V1.md Schritt 4b.
<!-- SECTION:DESCRIPTION:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Umgesetzt: source_cursor.full_read_at (V37), app.source.calendar-full-read-interval (1d); nach Ablauf wird der Sync-Token verworfen und der Kalender vollständig gelesen, Unverändertes wird nicht erneut gesendet.
<!-- SECTION:NOTES:END -->
