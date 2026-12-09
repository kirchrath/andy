---
id: TASK-17
title: Firefox meldet „Nicht sicher“ für andy.internal
status: Done
assignee: []
created_date: '2026-12-06T14:26:28Z'
updated_date: '2026-12-09T19:23:04Z'
labels:
  - v0
  - klärung
dependencies: []
ordinal: 17000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Firefox meldet „Nicht sicher“ für `https://andy.internal`, obwohl das Root-Zertifikat importiert ist und die Kette mit `openssl s_client` als `0 (ok)` geprüft wird. Ursache noch unklar.

Quelle: ROADMAP.md
<!-- SECTION:DESCRIPTION:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Geschlossen auf Entscheidung des Benutzers; nicht nachgestellt, Ursache blieb ungeklärt. Bei Wiederauftreten neue Aufgabe mit Firefox-Fehlercode anlegen.
<!-- SECTION:NOTES:END -->
