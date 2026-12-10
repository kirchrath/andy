---
id: TASK-47
title: andy-local von V0-Resten befreien
status: Done
assignee: []
created_date: '2026-12-09T19:13:22Z'
updated_date: '2026-12-09T19:16:20Z'
labels:
  - v1
  - idee
dependencies: []
ordinal: 47000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
andy-local kennt noch mehrere Services (jarName, SERVICE_WITH_OWN_SCHEMAS, --only, Tests mit andy-task.jar). Auf den einen Service andy vereinfachen (Rest aus TASK-33).
<!-- SECTION:DESCRIPTION:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
LocalApplication startet nur noch andy.jar (kein --only, kein currentSchema-Zweig); Tests auf andy.jar umgestellt.
<!-- SECTION:NOTES:END -->
