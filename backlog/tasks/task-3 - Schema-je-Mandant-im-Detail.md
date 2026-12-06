---
id: TASK-3
title: Schema je Mandant im Detail
status: Done
assignee: []
created_date: '2026-12-06T14:26:20Z'
updated_date: '2026-12-06T14:54:02Z'
labels:
  - v1
  - klärung
dependencies: []
ordinal: 3000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Namensschema der Mandantenschemas (Vorschlag `andy_t_<uuid ohne Bindestriche>`), Trennung der Module im Schema (z. B. Tabellenpräfixe), Ablauf von Flyway beim Anlegen eines Mandanten und bei Updates.

Quelle: V1.md
<!-- SECTION:DESCRIPTION:END -->

## Final Summary

<!-- SECTION:FINAL_SUMMARY:BEGIN -->
Entschieden (siehe V1.md): Schema t_<uuid ohne Bindestriche>, Tabellen ohne Modulpräfix, Flyway beim Start für alle aktiven Mandanten und sofort beim Anlegen, Fehler sperren nur den betroffenen Mandanten. Ort globaler Daten offen: TASK-34.
<!-- SECTION:FINAL_SUMMARY:END -->
