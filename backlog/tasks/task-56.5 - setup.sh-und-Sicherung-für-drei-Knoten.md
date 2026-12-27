---
id: TASK-56.5
title: setup.sh und Sicherung für drei Knoten
status: Done
assignee: []
created_date: '2026-12-27T14:39:30Z'
updated_date: '2026-12-27T17:24:54Z'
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

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
docker stack deploy startet geänderte Dienste gleichzeitig neu: kafka-1..3 und postgres-1..3 nacheinander ausrollen und jeweils auf gleichen Stand warten. Betriebsvariablen der drei Knoten: ANDY_DB_HOSTS, ANDY_KAFKA_BOOTSTRAP, ANDY_REPLICAS, ANDY_POSTGRES_VERSION.

Umgesetzt: setup.sh fragt nach 1 oder 3 Knoten, prüft und nummeriert sie, stellt das Zertifikat von Traefik aus und ändert etcd, postgres und kafka einzeln. Erprobt mit einer leeren Installation, einer Änderung unter laufenden Abfragen und nach dem Neustart aller Knoten. Jeder Knoten sichert selbst; eine Sicherung von Knoten 2 wurde in leere Datenbanken zurückgespielt.

Nachgeprüft mit beiden Varianten: leere Installation, alle Fragen beantwortet, öffentliche Domain, danach Anmeldung im Browser an beiden Oberflächen. Mit dem Secret des Tunnels wird cloudflared auf drei Knoten angelegt. setup.sh wartet jetzt auch, bis die Anmeldung über Traefik erreichbar ist.
<!-- SECTION:NOTES:END -->
