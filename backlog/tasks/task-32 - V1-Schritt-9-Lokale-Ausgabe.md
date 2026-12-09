---
id: TASK-32
title: 'V1 Schritt 9: Lokale Ausgabe'
status: In Progress
assignee: []
created_date: '2026-12-06T14:49:24Z'
updated_date: '2026-12-09T09:00:13Z'
labels:
  - v1
dependencies:
  - TASK-12
  - TASK-14
  - TASK-31
ordinal: 32000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Lokale Ausgabe mit mehreren Mandanten, einem Benutzer, ohne Anmeldung, Ereignisbus im Prozess.

Quelle: V1.md (Reihenfolge der Umsetzung)
<!-- SECTION:DESCRIPTION:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Zuschnitt (festgelegt): 9a andy-local startet nur andy (Gateway /api/andy, Hauptschlüssel per Umgebung); 9b lokale Mandantenverwaltung im Backend (Startmandant Persönlich, anlegen/umbenennen/löschen); 9c Frontend-Wechsler mit Verwalten und Hülle (Schlüsselbund → Hauptschlüssel, Geheimnisse, Health); 9d OAuth über Loopback; 9e lokale E2E, build-desktop.sh, Docs.
<!-- SECTION:NOTES:END -->
