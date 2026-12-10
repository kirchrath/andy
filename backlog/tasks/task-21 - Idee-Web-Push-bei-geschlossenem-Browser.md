---
id: TASK-21
title: 'Idee: Web Push bei geschlossenem Browser'
status: Done
assignee: []
created_date: '2026-12-06T14:26:30Z'
updated_date: '2026-12-09T22:04:08Z'
labels:
  - v0
  - idee
dependencies: []
ordinal: 21000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Benachrichtigungen auch bei geschlossenem Browser; braucht Service Worker, Push-Dienst und Schlüssel auf dem Server.

Quelle: ROADMAP.md (Schritt 15)
<!-- SECTION:DESCRIPTION:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Umgesetzt: Modul webpush (VAPID-Schlüssel je Mandant, verschlüsselt), Abos, Versand nur für Meldungen der Glocke, Service Worker, Schalter im Benutzermenü, PWA-Manifest und Icons. Siehe andy/README.md, Modul webpush.
<!-- SECTION:NOTES:END -->
