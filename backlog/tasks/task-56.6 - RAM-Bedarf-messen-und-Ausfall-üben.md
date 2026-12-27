---
id: TASK-56.6
title: RAM-Bedarf messen und Ausfall üben
status: To Do
assignee: []
created_date: '2026-12-27T14:39:31Z'
updated_date: '2026-12-27T17:05:10Z'
labels:
  - v1
dependencies: []
parent_task_id: TASK-56
ordinal: 63000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
RAM je Knoten messen, auch mit nur zwei laufenden Knoten, und daraus ableiten, ob 8 GB reichen. Anleitung für den Betrieb auf drei Knoten; jedes Gerät einmal absichtlich ausschalten.
<!-- SECTION:DESCRIPTION:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Gemessen in Containern, ohne Last: 2,6 bis 3,1 GB je Knoten. Beim Ausfall eines Knotens kommt auf den anderen kein Dienst hinzu (jeder höchstens einmal je Knoten). Ausfallzeiten stehen in swarm/AGENTS.md (Drei Knoten). Offen: dasselbe auf den echten Geräten und unter Last, jedes Gerät einmal ausschalten.
<!-- SECTION:NOTES:END -->
