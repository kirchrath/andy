---
id: TASK-56
title: Ausfallsicherer Betrieb auf drei Knoten
status: In Progress
assignee: []
created_date: '2026-12-27T13:43:18Z'
updated_date: '2026-12-27T14:39:22Z'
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

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Entschieden am 27.12.2026: Das erste Deployment startet direkt auf drei Knoten. Fällt ein Gerät aus, soll Andy ohne Pause weiterlaufen (mehrere Instanzen von andy). PostgreSQL: Patroni mit etcd, drei Kopien, automatisches Umschalten, synchron. HTTPS: Zertifikat aus step-ca, 1 Jahr gültig, als versioniertes Docker-Secret, Traefik auf allen Knoten. Heimnetz: gemeinsame Adresse per keepalived.

Befunde im Code: Die fünf Zeitpläne in andy und die Löschung in andy-admin laufen ohne Sperre, mehrere Instanzen würden doppelt arbeiten. Live-Aktualisierungen (enableSimpleBroker) erreichen nur Verbindungen derselben Instanz. Dateien liegen in der Datenbank, kein geteilter Ordner nötig.

Zwingend: Zustandsbehaftete Dienste fest an Knoten binden (sonst startet Swarm sie mit leerem Volume). Der Controller-Listener von Kafka läuft heute ohne TLS und Anmeldung auf localhost, im Verbund braucht er beides. Images nur aus der Registry. Die Sicherung muss den Ausfall des Knotens mit dem Timer überstehen.

Entschieden am 27.12.2026 (zweite Runde): Fällt das Gerät mit der aktiven Datenbank aus, ist eine kurze Unterbrechung in Ordnung (Dauer wird gemessen). PostgreSQL-Image: Spilo (ghcr.io/zalando/spilo-18). Mehrere Instanzen von andy stimmen sich über eine PostgreSQL-Sperre (Zeitpläne) und Kafka (Live-Aktualisierungen) ab, keine neue Abhängigkeit. Der Betrieb auf einem einzelnen Rechner bleibt erhalten; die Drei-Knoten-Variante bekommt eigene Stack-Dateien.
<!-- SECTION:NOTES:END -->
