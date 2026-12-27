---
id: TASK-56.3
title: Kafka-Verbund mit drei Knoten
status: Done
assignee: []
created_date: '2026-12-27T14:39:27Z'
updated_date: '2026-12-27T16:10:46Z'
labels:
  - v1
dependencies: []
parent_task_id: TASK-56
ordinal: 60000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Drei fest gebundene Instanzen, Replikation 3, mindestens 2 synchron, auch für automatisch angelegte Topics. Controller-Listener mit TLS und Anmeldung, ANONYMOUS ist kein Superuser mehr. Zertifikat für alle drei Namen.
<!-- SECTION:DESCRIPTION:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
swarm/kafka-cluster.yml, swarm/kafka-init.yml, Wurzelzertifikat als Docker-Config. Gemessen: etwa 10 s Pause beim Senden nach dem Ausfall eines Knotens, keine Nachricht verloren.
<!-- SECTION:NOTES:END -->
