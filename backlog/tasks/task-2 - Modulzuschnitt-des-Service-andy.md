---
id: TASK-2
title: Modulzuschnitt des Service andy
status: Done
assignee: []
created_date: '2026-12-06T14:26:19Z'
updated_date: '2026-12-06T14:51:32Z'
labels:
  - v1
  - klärung
dependencies: []
ordinal: 2000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Paketnamen und Grenzen der Module festlegen; wie die Modulgrenzen abgesichert werden (z. B. ArchUnit); ob `andy-local`, `andy-platform` und die Class Loader je Service noch gebraucht werden.

Quelle: V1.md
<!-- SECTION:DESCRIPTION:END -->

## Final Summary

<!-- SECTION:FINAL_SUMMARY:BEGIN -->
Entschieden (siehe V1.md): ein Maven-Modul andy/, Pakete de.kirchrath.andy.<modul> mit Unterpaket api, Grenzen per ArchUnit, andy-platform wird Modul platform, andy-local wird schlanker Starter.
<!-- SECTION:FINAL_SUMMARY:END -->
