---
id: TASK-44
title: 'E2E: Ziele, OAuth-Verbindungen und Meldungen testen'
status: Done
assignee: []
created_date: '2026-12-09T08:45:45Z'
updated_date: '2026-12-09T16:08:19Z'
labels:
  - v1
  - idee
dependencies: []
ordinal: 44000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Die E2E-Tests (TASK-31 Teil 5) decken Ziele, OAuth-Verbindungen und Meldungen nicht ab, weil sie fremde Server bzw. OAuth-Quellen brauchen (z. B. CalDAV-Testserver, OAuth-Stub). Vorschläge zur Auswahl vorlegen, bevor etwas gebaut wird.
<!-- SECTION:DESCRIPTION:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Umgesetzt: e2e/tests/targets.spec.ts mit provider-stub (CalDAV, Google-OAuth/Tasks, Gmail-Quelle), Meldungen Ziel/Quelle neu verbinden.
<!-- SECTION:NOTES:END -->
