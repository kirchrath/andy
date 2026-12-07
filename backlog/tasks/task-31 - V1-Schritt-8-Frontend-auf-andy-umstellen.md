---
id: TASK-31
title: 'V1 Schritt 8: Frontend auf andy umstellen'
status: To Do
assignee: []
created_date: '2026-12-06T14:49:23Z'
updated_date: '2026-12-07T05:51:44Z'
labels:
  - v1
dependencies:
  - TASK-30
ordinal: 31000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Das bestehende Frontend wird auf einmal auf `andy` umgestellt, wenn das Backend alle Bereiche von V0 kann: Header `X-Andy-Tenant`, Mandanten-Wechsler, neue Typen, Quellen und Ziele, Benachrichtigungen; Lebensbereiche entfallen.

Quelle: V1.md (Reihenfolge der Umsetzung)
<!-- SECTION:DESCRIPTION:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Aus TASK-5: Alle Routen des Frontends wandern unter /t/<uuid>/…; Einstieg / leitet auf den zuletzt genutzten Mandanten weiter.

Monitoring entfällt: das V1-Frontend bekommt keinen Monitoring-Eintrag (V0-Platzhalter /monitoring wird nicht übernommen).

Geändert: kein Header X-Andy-Tenant, der Mandant steht im API-Pfad /t/{tenantId}/…; Benachrichtigungen nur für den geöffneten Mandanten (/user/queue/tenants/{tenantId}/notifications).
<!-- SECTION:NOTES:END -->
