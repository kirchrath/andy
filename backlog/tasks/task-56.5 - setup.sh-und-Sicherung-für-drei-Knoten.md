---
id: TASK-56.5
title: setup.sh und Sicherung für drei Knoten
status: To Do
assignee: []
created_date: '2026-12-27T14:39:30Z'
labels:
  - v1
dependencies: []
parent_task_id: TASK-56
ordinal: 62000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
setup.sh fragt nach der Variante (ein Rechner oder drei Knoten) und braucht für drei Knoten eine Registry. docker exec erreicht nur Container des eigenen Knotens, das muss auf drei Knoten anders gelöst werden. Die Sicherung läuft weiter, wenn der Knoten mit dem Timer ausfällt.
<!-- SECTION:DESCRIPTION:END -->
