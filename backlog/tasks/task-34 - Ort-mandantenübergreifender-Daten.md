---
id: TASK-34
title: Ort mandantenübergreifender Daten
status: Done
assignee: []
created_date: '2026-12-06T14:54:01Z'
updated_date: '2026-12-06T14:59:45Z'
labels:
  - v1
  - klärung
dependencies: []
ordinal: 34000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Wo liegen Daten, die keinem Mandanten gehören: Register der Mandanten (für Flyway beim Start und den Mandantenkontext), Konten, Zugangsdaten und Schlüssel je Benutzer (TASK-13), persönliche Benachrichtigungen (TASK-11)? Vorschläge waren ein globales Schema (z. B. andy_global mit db/migration/global) oder ein Schema je Benutzer. Bei TASK-3 auf später verschoben.

Quelle: V1.md
<!-- SECTION:DESCRIPTION:END -->

## Final Summary

<!-- SECTION:FINAL_SUMMARY:BEGIN -->
Entschieden (siehe V1.md): globales Schema andy (db/migration/global) mit dem Register der Mandanten; Daten je Benutzer im Schema des Mandanten, Konto je Mandant getrennt verbunden; Benachrichtigungen im Mandantenschema, Abfrage über alle Mitgliedschaften.
<!-- SECTION:FINAL_SUMMARY:END -->
