---
id: TASK-6
title: Neue Element-Typen im Detail
status: Done
assignee: []
created_date: '2026-12-06T14:26:21Z'
updated_date: '2026-12-06T15:51:14Z'
labels:
  - v1
  - klärung
dependencies: []
ordinal: 6000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Felder, Status und Bearbeitung von Einkaufszettel, Vertrag und Rechnung; Größengrenze der Dateien in Postgres; ob Rechnung und Vertrag Ziele haben (z. B. Ablage-Ordner).

Quelle: V1.md
<!-- SECTION:DESCRIPTION:END -->

## Final Summary

<!-- SECTION:FINAL_SUMMARY:BEGIN -->
Entschieden in V1.md: Vertrag aktiv/gekündigt/beendet; Rechnung offen/bezahlt/storniert (storniert erledigt die Zahlungsaufgabe); Dateigröße je Mandant einstellbar, Standard 10 MB; keine Ziele für Vertrag und Rechnung in V1; Bearbeiten wie alle Elemente, Aufgaben werden angepasst; Einkaufsposten von allen bearbeitbar, gleiche offene Posten erhöhen die Menge, 'Abgehakte entfernen'.
<!-- SECTION:FINAL_SUMMARY:END -->
