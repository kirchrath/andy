---
id: TASK-56.2
title: Mehrere Instanzen von andy und andy-admin
status: Done
assignee: []
created_date: '2026-12-27T14:39:25Z'
updated_date: '2026-12-27T16:07:53Z'
labels:
  - v1
dependencies: []
parent_task_id: TASK-56
ordinal: 59000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Zeitpläne laufen über eine PostgreSQL-Sperre nur einmal; Live-Aktualisierungen gehen über Kafka an alle Instanzen. Mandanten-Migration beim gleichzeitigen Start prüfen. Die lokale Ausgabe bleibt unverändert.
<!-- SECTION:DESCRIPTION:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Zeitpläne nur in der führenden Instanz (Sperre in PostgreSQL), Signale über andy_platform_push an alle, Migration und erster Aufbau beim gleichzeitigen Start getestet, ANDY_REPLICAS und Healthcheck. Echte Instanzen im Stack prüft TASK-56.6.
<!-- SECTION:NOTES:END -->
