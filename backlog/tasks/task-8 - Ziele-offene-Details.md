---
id: TASK-8
title: 'Ziele: offene Details'
status: Done
assignee: []
created_date: '2026-12-06T14:26:22Z'
updated_date: '2026-12-06T15:45:09Z'
labels:
  - v1
  - klärung
dependencies: []
ordinal: 8000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Wohin Markdown-Dateien auf dem Server geschrieben werden (WebDAV?, lokal ein Ordner) und ihr Aufbau (Front Matter?); Verhalten beim Archivieren von Notizen; Anzeige des Sync-Status im Frontend; Link zu Andy ohne Mandant in der URL.

Quelle: V1.md
<!-- SECTION:DESCRIPTION:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Aus TASK-5: Der Link zu Andy in den Zielen trägt den Mandanten im Pfad (/t/<uuid>/…); dieser Teil ist erledigt.
<!-- SECTION:NOTES:END -->

## Final Summary

<!-- SECTION:FINAL_SUMMARY:BEGIN -->
Entschieden in V1.md: Markdown-Ziel auf dem Server per WebDAV, lokal ein Ordner; Datei mit YAML-Front-Matter und Text, Dateiname aus dem Titel; archivierte Notizen bleiben im Ziel und werden markiert; Sync-Status als Symbol in Listen bei Problemen und Karte 'Ziele' in den Details.
<!-- SECTION:FINAL_SUMMARY:END -->
