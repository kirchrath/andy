---
id: TASK-29
title: 'V1 Schritt 6: Einkaufszettel, Vertrag, Rechnung'
status: Done
assignee: []
created_date: '2026-12-06T14:49:22Z'
updated_date: '2026-12-09T16:23:33Z'
labels:
  - v1
dependencies:
  - TASK-6
  - TASK-10
  - TASK-28
ordinal: 29000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Neue Element-Typen mit Dateien in Postgres, Kündigungs- und Zahlungsaufgaben, Abonnement des Einkaufszettels.

Quelle: V1.md (Reihenfolge der Umsetzung)
<!-- SECTION:DESCRIPTION:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
6a-1: Modul shopping (REST, Events andy_shopping_item, Push shopping) umgesetzt. 6a-2: KI-Aktion (Typ SHOPPING, Anweisungen ADD/CHECK) umgesetzt. Datei-Baustein document (Postgres, multipart, Limit 10 MB) umgesetzt. 6b: Modul contract (REST, Kündigungstermin, Kündigungsaufgabe) umgesetzt. KI-Typ CONTRACT umgesetzt. 6c: Modul invoice (REST, Zahlungsaufgabe, Kopplung Aufgabe/Status, KI-Typ INVOICE) umgesetzt. Zeitplaner für die Aufgabe der nächsten Laufzeit umgesetzt. 6a-3: Abonnement als Ziel-Art SHOPPING (CalDAV, Google Tasks mit Liste „Einkauf“) umgesetzt. Offen: Dateigröße je Mandant durch den Betreiber (andy-admin).

Dateigröße je Mandant: der Wert aus andy-admin (max_file_size_bytes im Register) gilt jetzt beim Hochladen (platform.api.TenantLimits, Standard app.document.max-size). TASK-29 damit vollständig.
<!-- SECTION:NOTES:END -->
