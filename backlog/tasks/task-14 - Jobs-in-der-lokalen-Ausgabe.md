---
id: TASK-14
title: Jobs in der lokalen Ausgabe
status: Done
assignee: []
created_date: '2026-12-06T14:26:26Z'
updated_date: '2026-12-06T20:28:04Z'
labels:
  - v1
  - klärung
dependencies: []
ordinal: 14000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Wie Planer und Arbeiter ohne Kafka im Ereignisbus im Prozess laufen.

Quelle: V1.md
<!-- SECTION:DESCRIPTION:END -->

## Final Summary

<!-- SECTION:FINAL_SUMMARY:BEGIN -->
Entschieden in V1.md: Planer und Arbeiter unverändert, Job-Topics über den Ereignisbus im Prozess, Arbeiter im Thread-Pool; offene Jobs werden nach Neustart neu geplant.
<!-- SECTION:FINAL_SUMMARY:END -->
