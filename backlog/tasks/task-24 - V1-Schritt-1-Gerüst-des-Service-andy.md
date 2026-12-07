---
id: TASK-24
title: 'V1 Schritt 1: Gerüst des Service andy'
status: Done
assignee: []
created_date: '2026-12-06T14:49:19Z'
updated_date: '2026-12-07T06:34:17Z'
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

Umgesetzt in den Teilschritten a) bis f): Gerüst und Modulregeln, platform, Register und Flyway, Mandant im REST-Pfad, Mandant im Event-Header (global = true nur in tenant und platform), Push je Mandant (/topic/tenants/{id}/…, /user/queue/tenants/{id}/…, SUBSCRIBE nur als Mitglied eines aktiven Mandanten). Offen für spätere Schritte: Retry/DLT-Konfiguration für andy, kafka-api.yaml (TASK-25), Prüfung gesperrter Mandanten in Handlern.

Nachgezogen: ein Retry-Topic je Handler (@EventHandler retryTopic), ein Dead-Letter-Topic für den Service (andy_andy_dlt), Consumer-Gruppe je Modul (andy-<modul>), Events gesperrter Mandanten als Fehler, unbekannter/gelöschter mit Warnung verworfen. Offen bleibt nur kafka-api.yaml (TASK-25).
<!-- SECTION:NOTES:END -->
