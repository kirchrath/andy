---
id: TASK-1
title: 'Ereignisbus: kafka-api.yaml zur Dokumentation?'
status: Done
assignee: []
created_date: '2026-12-06T14:26:18Z'
updated_date: '2026-12-06T15:03:36Z'
labels:
  - v1
  - klärung
dependencies: []
ordinal: 1000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Klären, ob die Module im Service `andy` weiterhin eine `kafka-api.yaml` zur Dokumentation ihrer Events erzeugen, obwohl die Event-Klassen direkt geteilt werden.

Quelle: V1.md
<!-- SECTION:DESCRIPTION:END -->

## Final Summary

<!-- SECTION:FINAL_SUMMARY:BEGIN -->
Entschieden (siehe V1.md): andy erzeugt andy/kafka-api.yaml zur Dokumentation (ohne Kopien, ohne Generierung innerhalb von andy); Events von andy-admin werden wie bisher aus dessen kafka-api.yaml generiert.
<!-- SECTION:FINAL_SUMMARY:END -->
