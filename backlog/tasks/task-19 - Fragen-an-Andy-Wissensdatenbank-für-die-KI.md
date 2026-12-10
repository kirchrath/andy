---
id: TASK-19
title: Fragen an Andy (Wissensdatenbank für die KI)
status: Done
assignee: []
created_date: '2026-12-06T14:26:29Z'
updated_date: '2026-12-09T20:57:29Z'
labels:
  - v0
  - idee
dependencies: []
ordinal: 19000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Alles, was im System ist, wird einer Wissensdatenbank für eine KI bereitgestellt (Daten nur an den KI-Anbieter des eigenen Mandanten). Verwandt: ASK.md.

Quelle: ROADMAP.md (Idee 13a)
<!-- SECTION:DESCRIPTION:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Entscheidungen: Modul ask in andy, Lesemodell aus Events wie graph, Werkzeug-Aufrufe, Chat mit Verlauf und SSE. Plan in ASK.md (V1); Umsetzung nur mit ausdrücklichem Auftrag.

Umgesetzt: Modul ask (Lesemodell, Werkzeuge, Unterhaltungen mit SSE), Seite „Fragen“, Limits in der KI-Einstellung, Gateway- und E2E-Stub-Anpassung. Offen: E2E-Test e2e/tests/ask.spec.ts ist geschrieben, aber noch nicht gegen die Umgebung gelaufen.
<!-- SECTION:NOTES:END -->
