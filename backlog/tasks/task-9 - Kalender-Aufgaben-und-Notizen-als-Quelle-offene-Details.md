---
id: TASK-9
title: 'Kalender, Aufgaben und Notizen als Quelle: offene Details'
status: Done
assignee: []
created_date: '2026-12-06T14:26:23Z'
updated_date: '2026-12-06T15:38:11Z'
labels:
  - v1
  - klärung
dependencies: []
ordinal: 9000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Was „gelöscht“ bei Notizen bedeutet; ob Elemente aus einer Quelle in andere Ziele des Benutzers gehen; Delta bei Markdown und OneNote; Abruf jede Minute und Rate-Limits der Anbieter; Werte für den Zeitraum beim ersten Verbinden.

Quelle: V1.md
<!-- SECTION:DESCRIPTION:END -->

## Final Summary

<!-- SECTION:FINAL_SUMMARY:BEGIN -->
Entschieden in V1.md (Entscheidungen): gelöschte Notiz wird archiviert; Elemente aus Quellen gehen in andere Ziele, nie in die eigene Quelle; Delta für Markdown/OneNote über Änderungszeit plus Hash; Ratenbegrenzung je Konto mit Backoff bis 15 Minuten; Zeitraum beim ersten Verbinden frei, vorausgewählt 30 Tage.
<!-- SECTION:FINAL_SUMMARY:END -->
