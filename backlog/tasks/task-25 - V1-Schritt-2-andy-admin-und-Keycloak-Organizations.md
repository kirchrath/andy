---
id: TASK-25
title: 'V1 Schritt 2: andy-admin und Keycloak Organizations'
status: To Do
assignee: []
created_date: '2026-12-06T14:49:20Z'
updated_date: '2026-12-06T14:51:32Z'
labels:
  - v1
dependencies:
  - TASK-4
  - TASK-24
ordinal: 25000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Neuer Service `andy-admin` mit eigenem Frontend und Betreiber-Realm; Mandanten anlegen, sperren, löschen, Export; Mandanten-Events `andy_admin_tenant`; Einladungen von Mitgliedern in Andy.

Quelle: V1.md (Reihenfolge der Umsetzung)
<!-- SECTION:DESCRIPTION:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Offen aus TASK-2: andy-platform geht in andy auf; klären, was andy-admin davon braucht (z. B. Ereignisbus zum Senden von andy_admin_tenant) und wie es das bekommt.
<!-- SECTION:NOTES:END -->
