---
id: TASK-25
title: 'V1 Schritt 2: andy-admin und Keycloak Organizations'
status: In Progress
assignee: []
created_date: '2026-12-06T14:49:20Z'
updated_date: '2026-12-07T07:33:51Z'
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

Entschieden: Spring Kafka direkt (kein platform), Teilschritte a) bis h) Backend zuerst (V1.md, Vorgehen in Schritt 2), Frontend in admin-frontend/, Realm andy-admin.

Teilschritt b) erledigt: Mandanten mit Zuständen und REST in andy-admin (andy-admin/AGENTS.md). Offen: Kann der Betreiber einen Löschantrag zurücknehmen (unlock aus DELETION_REQUESTED)? Bisher nur LOCKED -> ACTIVE.

Entschieden: Der Betreiber nimmt einen Löschantrag per unlock zurück (DELETION_REQUESTED -> ACTIVE, deleteAfter entfällt).

Teilschritt c1 erledigt: kafka-api.yaml von andy (springdoc), Rückmeldung andy_tenant_status in andy-admin (Retry, andy_admin_dlt). Entschieden für c2: andy_admin_tenant als vollständiger Stand, Größengrenze im Register von andy (V1.md, Events zwischen andy-admin und andy).
<!-- SECTION:NOTES:END -->
