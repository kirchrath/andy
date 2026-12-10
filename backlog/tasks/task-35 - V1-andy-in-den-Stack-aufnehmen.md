---
id: TASK-35
title: 'V1: andy in den Stack aufnehmen'
status: Done
assignee: []
created_date: '2026-12-07T11:55:26Z'
updated_date: '2026-12-09T16:49:27Z'
labels:
  - v1
  - klärung
dependencies: []
ordinal: 35000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Der Service andy (Version 1, siehe V1.md) läuft noch nicht im Docker Stack. Ohne ihn beantwortet niemand die Mandanten-Events von andy-admin; neue Mandanten bleiben im Stack in PROVISIONING. Aufnehmen spätestens mit Schritt 10 (Umstieg), offen: Zeitpunkt und ob andy schon vorher neben den bisherigen Services laufen soll.
<!-- SECTION:DESCRIPTION:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Mit Teilschritt g) von TASK-25 braucht andy im Stack das Secret des Keycloak-Clients andy (app.keycloak.client-secret); configure.sh legt den Client an, setzt aber noch kein Secret für ihn.

Entschieden: kein Parallelbetrieb von V0 und V1; Konflikte mit V0 (z. B. Topic andy_task_task) spielen keine Rolle. Offen bleibt die ACL: kafka-init erlaubt einem Service nur das Schreiben in andy_<service>_*, andy schreibt aber andy_<modul>_* (z. B. andy_task_task, andy_tenant_status).

Für den Stack: Docker-Secret für den Hauptschlüssel (app.crypto.master-key, Base64 von 32 Bytes; setup.sh erzeugt ihn), siehe andy/README.md „Verschlüsselung“. Ohne ihn startet andy nicht.

Umgesetzt: swarm/andy.yml, V0-Stack-Dateien entfernt, Kafka-Präfix-ACL für andy (kafka-init), setup.sh/README/swarm/AGENTS.md angepasst. Kein Parallelbetrieb; Datenübernahme aus V0 bleibt offen (TASK-33). Nur statisch geprüft (docker stack config, bash -n); Deploy/setup.sh nicht ausgeführt.
<!-- SECTION:NOTES:END -->
