---
id: TASK-33
title: 'V1 Schritt 10: V0 ablösen'
status: Done
assignee: []
created_date: '2026-12-06T14:49:24Z'
updated_date: '2026-12-09T19:13:22Z'
labels:
  - v1
dependencies:
  - TASK-32
ordinal: 33000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
V1 im Heimnetz in Betrieb nehmen (Neustart ohne Daten), V0-Services, -Stack-Dateien und -Dokumentation entfernen.

Quelle: V1.md (Reihenfolge der Umsetzung)
<!-- SECTION:DESCRIPTION:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Die V0-Stack-Dateien sind mit TASK-35 entfernt; offen: V0-Module, Dokumentation, Datenübernahme.

Erledigt: V0-Module entfernt (Reaktor nur andy-local, andy, andy-admin), Dokumentation auf V1 umgeschrieben, outlook-plugin bleibt bis es eine Quelle in andy gibt, keine Datenübernahme (Neustart). Rest: V0-Reste in andy-local (jarName, SERVICE_WITH_OWN_SCHEMAS, --only mit mehreren Services) sind noch nicht vereinfacht.
<!-- SECTION:NOTES:END -->
