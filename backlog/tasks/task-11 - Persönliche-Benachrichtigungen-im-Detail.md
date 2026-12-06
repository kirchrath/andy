---
id: TASK-11
title: Persönliche Benachrichtigungen im Detail
status: Done
assignee: []
created_date: '2026-12-06T14:26:24Z'
updated_date: '2026-12-06T15:42:57Z'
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

## Final Summary

<!-- SECTION:FINAL_SUMMARY:BEGIN -->
Entschieden in V1.md: Zustellung per STOMP an /user/queue/notifications; Meldungen verschwinden automatisch bei Behebung, nicht wegklickbar; 'KI-Schlüssel ungültig' an alle Owner; Desktop-Benachrichtigung einmal beim Entstehen.
<!-- SECTION:FINAL_SUMMARY:END -->
