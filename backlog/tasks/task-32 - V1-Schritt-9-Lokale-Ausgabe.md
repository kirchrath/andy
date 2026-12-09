---
id: TASK-32
title: 'V1 Schritt 9: Lokale Ausgabe'
status: Done
assignee: []
created_date: '2026-12-06T14:49:24Z'
updated_date: '2026-12-09T19:14:54Z'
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

Stand: 9a, 9b, 9d, 9e und die Hülle aus 9c erledigt (lokale E2E in e2e/tests-local, 8 Tests). Offen: Umschalter im Frontend mit Anlegen/Umbenennen/Löschen (wartet auf TASK-45, OpenAPI der lokalen Endpunkte); build-desktop.sh läuft unverändert, Installer ist Stufe 5 (LOCAL.md).

Mandantenverwaltung im Frontend umgesetzt (Einstellungen → Mandanten, TenantStore mit AndyLocalClient, openapi-local.yaml); 9c vollständig.

Abgeschlossen; Installer (Stufe 5) als eigene Aufgabe im Backlog, V0-Reste in andy-local ebenfalls.
<!-- SECTION:NOTES:END -->
