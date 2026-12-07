---
id: TASK-25
title: 'V1 Schritt 2: andy-admin und Keycloak Organizations'
status: To Do
assignee: []
created_date: '2026-12-06T14:49:20Z'
updated_date: '2026-12-07T05:28:59Z'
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

Aus Schritt 1c: andy veröffentlicht TenantStatusEventDto (READY, FAILED, DELETED) auf andy_tenant_status; die kafka-api.yaml von andy (GenerateOpenApiTest) fehlt noch und wird mit andy-admin gebraucht. Die Abläufe create/lock/unlock/delete stehen im TenantApplicationService bereit, der Handler für andy_admin_tenant fehlt.
<!-- SECTION:NOTES:END -->
