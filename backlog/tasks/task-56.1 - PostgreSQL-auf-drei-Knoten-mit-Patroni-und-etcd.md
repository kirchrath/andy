---
id: TASK-56.1
title: PostgreSQL auf drei Knoten mit Patroni und etcd
status: Done
assignee: []
created_date: '2026-12-27T14:39:23Z'
updated_date: '2026-12-27T15:13:22Z'
labels:
  - v1
dependencies: []
parent_task_id: TASK-56
ordinal: 58000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Spilo 18 und etcd, je Knoten eine fest gebundene Instanz, synchron. andy, andy-admin und Keycloak verbinden sich immer mit der aktiven Datenbank. Umschalten beim Ausfall messen, keine bestätigte Änderung darf verloren gehen.
<!-- SECTION:DESCRIPTION:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Vorversuch am 27.12.2026 (drei etcd 3.6.7 und drei Spilo 4.1-p2 als Container auf einem Rechner, Java schreibt laufend über eine JDBC-Adresse mit drei Hosts und targetServerType=primary, je Fall ein Lauf). Keine bestätigte Änderung ging verloren.

synchronous_mode true, Standardzeiten: aktive Datenbank fällt aus 35 bis 36 s Pause, eine Kopie fällt aus 37 s Pause (Schreiben wartet auf genau diese Kopie).
synchronous_mode quorum, ttl 20, loop_wait 5, retry_timeout 5: aktive Datenbank fällt aus 23 bis 26 s, eine Kopie fällt aus keine Pause (längste Lücke 0,13 s). Diese Einstellung verwenden.

Fällt ein zweites Gerät aus, wenige Sekunden nachdem das erste zurück ist, wurde im Vorversuch in 45 s keine Datenbank aktiv (etcd antwortete zunächst nicht). Im Betrieb nach einem Ausfall erst warten, bis alle drei gleichauf sind.

Image: Spilo 4.1-p2 vom April 2026 enthält PostgreSQL 18.3 und Patroni 4.1.0, der Stack nutzt heute 18.7. Ein eigenes Image aus postgres:18.7 und Patroni 4.1.6 ließ sich bauen (782 MB statt 2,3 GB), lief aber noch nicht im Verbund. Nicht geprüft: Verhalten im Swarm und mit Hikari in andy.

Umgesetzt: swarm/postgres-cluster.yml und Image andy-postgres (postgres:18.7, Patroni 4.1.6). Auf drei Swarm-Knoten (Container) mit hart ausgeschalteten Knoten gemessen: aktive Datenbank 19 s Pause, Kopie keine Pause, nichts verloren. Offen: Verschlüsselung des Netzes auf den Geräten prüfen; setup.sh wählt die Variante erst mit TASK-56.5.
<!-- SECTION:NOTES:END -->
