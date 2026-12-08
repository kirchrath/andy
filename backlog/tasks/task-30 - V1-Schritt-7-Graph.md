---
id: TASK-30
title: 'V1 Schritt 7: Graph'
status: Done
assignee: []
created_date: '2026-12-06T14:49:23Z'
updated_date: '2026-12-08T22:34:07Z'
labels:
  - v1
dependencies:
  - TASK-29
ordinal: 30000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Graph je Mandant aus den Events der Module, Neuaufbau aus der Datenbank.

Quelle: V1.md (Reihenfolge der Umsetzung)
<!-- SECTION:DESCRIPTION:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Teil 1 umgesetzt: Graph je Mandant aus den Ereignissen der sechs Module, GET /t/{tenantId}/graph. Offen: Neuaufbau aus den Tabellen (api-Schnittstellen, Endpunkt, Neuaufbau beim Start).

Teil 2 umgesetzt: <Element>EventSource je Modul, POST /t/{tenantId}/graph/rebuild, Neuaufbau beim Start (leere Graphen).
<!-- SECTION:NOTES:END -->
