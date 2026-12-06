---
id: TASK-5
title: 'Aktiver Mandant: offene Details'
status: Done
assignee: []
created_date: '2026-12-06T14:26:21Z'
updated_date: '2026-12-06T15:02:44Z'
labels:
  - v1
  - klärung
dependencies: []
ordinal: 5000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Statuscode bei fehlendem Header `X-Andy-Tenant` bzw. ohne Mitgliedschaft; ob Links einen Mandanten-Parameter fürs Frontend tragen; mehrere Tabs mit verschiedenen Mandanten.

Quelle: V1.md
<!-- SECTION:DESCRIPTION:END -->

## Final Summary

<!-- SECTION:FINAL_SUMMARY:BEGIN -->
Entschieden (siehe V1.md): immer 404 bei fehlendem/ungültigem Header, unbekanntem/gesperrtem Mandanten oder fehlender Mitgliedschaft; Frontend-Routen unter /t/<uuid>/…; je Tab eigener Mandant, zuletzt genutzter im localStorage.
<!-- SECTION:FINAL_SUMMARY:END -->
