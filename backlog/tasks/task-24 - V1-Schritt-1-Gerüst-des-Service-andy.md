---
id: TASK-24
title: 'V1 Schritt 1: Gerüst des Service andy'
status: In Progress
assignee: []
created_date: '2026-12-06T14:49:19Z'
updated_date: '2026-12-07T05:51:43Z'
labels:
  - v1
dependencies:
  - TASK-1
  - TASK-2
  - TASK-3
  - TASK-5
  - TASK-34
ordinal: 24000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Neuer Ordner `andy/` im Maven-Reaktor neben V0: Modulgrenzen, Mandantenkontext (Header `X-Andy-Tenant`, Claim `andy_tenants`), Schema je Mandant mit Flyway, Kafka-Header `andy-tenant`, Push je Mandant.

Quelle: V1.md (Reihenfolge der Umsetzung)
<!-- SECTION:DESCRIPTION:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
TASK-2 erledigt: Struktur siehe V1.md (Aufbau von andy, Modulgrenzen, andy-platform und andy-local).

Geändert in 1d: Mandant im REST-Pfad /t/{tenantId}/… statt Header X-Andy-Tenant (V1.md, Aktiver Mandant).
<!-- SECTION:NOTES:END -->
