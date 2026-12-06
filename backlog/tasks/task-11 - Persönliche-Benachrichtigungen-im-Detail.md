---
id: TASK-11
title: Persönliche Benachrichtigungen im Detail
status: To Do
assignee: []
created_date: '2026-12-06T14:26:24Z'
updated_date: '2026-12-06T14:59:45Z'
labels:
  - v1
  - klärung
dependencies: []
ordinal: 11000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Wo Benachrichtigungen gespeichert werden (je Benutzer, außerhalb der Mandantenschemas?), wie sie zugestellt werden (STOMP-Ziel je Benutzer) und wann sie verschwinden.

Quelle: V1.md
<!-- SECTION:DESCRIPTION:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Aus TASK-34: Benachrichtigungen liegen im Schema des Mandanten beim Konto; das Frontend fragt sie über alle Mitgliedschaften ab (Endpunkt ohne Mandanten-Header). Offen bleiben Zustellung und Lebensdauer.
<!-- SECTION:NOTES:END -->
