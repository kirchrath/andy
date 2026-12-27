---
id: TASK-56.7
title: Defektes Gerät im Drei-Knoten-Betrieb ersetzen
status: To Do
assignee: []
created_date: '2026-12-27T17:08:53Z'
labels:
  - v1
dependencies: []
parent_task_id: TASK-56
ordinal: 64000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Anleitung (und falls nötig ein Skript), um ein dauerhaft ausgefallenes Gerät zu ersetzen: alten Knoten aus dem Swarm entfernen, neues Gerät aufnehmen, Label andy.node setzen, etcd-Mitglied ersetzen, Kopien von PostgreSQL und Kafka neu aufbauen lassen.

Besonders bei Knoten 1: step-ca.tar muss vor dem ersten Start von step-ca zurück in das Volume, sonst entsteht eine neue CA und alle Zertifikate werden neu ausgestellt. Auch .andy-setup.env liegt nur dort. Vorgehen vorher in einer Testumgebung erproben.
<!-- SECTION:DESCRIPTION:END -->
