---
id: TASK-56
title: Ausfallsicherer Betrieb auf drei Knoten
status: To Do
assignee: []
created_date: '2026-12-27T13:43:18Z'
labels:
  - v1
  - klärung
dependencies: []
ordinal: 56000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Entschieden am 27.12.2026: Andy läuft auf drei gleichen Mini-PCs (linux/amd64, 4 Kerne, je 8 GB RAM, aufrüstbar auf 32 GB) und soll weiterlaufen, wenn ein Gerät ausfällt. Das ändert die Entscheidung „ein Knoten“ (AGENTS.md und swarm/AGENTS.md, Betrieb).

Heute hindern daran: Alle Daten liegen in lokalen Volumes; Traefik, Kafka, andy und andy-admin lesen das Root-Zertifikat aus dem lokalen Volume von step-ca; setup.sh und swarm/backup/ greifen per docker ps und docker exec nur auf Container des eigenen Knotens zu; PostgreSQL, Kafka und Keycloak laufen mit je einer Instanz.

Zu klären: PostgreSQL-Replikation mit automatischem Umschalten, Kafka-Verbund mit drei Knoten, Keycloak und step-ca, Verteilung des Root-Zertifikats, Speicherort der Traefik-Zertifikate, feste Adresse im Heimnetz, mehrere Instanzen von andy (Planer, WebSocket), RAM-Bedarf je Knoten, ob das erste Deployment zuerst auf einem Knoten startet.
<!-- SECTION:DESCRIPTION:END -->
