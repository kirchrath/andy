---
id: TASK-56.8
title: Geräte mit einem USB-Stick installieren und verbinden
status: In Progress
assignee: []
created_date: '2026-12-28T14:59:42Z'
updated_date: '2026-12-28T17:49:44Z'
labels:
  - v1
dependencies: []
parent_task_id: TASK-56
ordinal: 65000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Ein auf dem Mac gebautes USB-Image installiert die drei Geräte, swarm/usb/connect.sh verbindet sie danach per SSH. Entscheidungen: ein Stick mit Auswahl des Knotens beim Start; vor dem Löschen eine Rückfrage; Pakete aus dem Internet; Bau in Docker; Anmeldung nur mit SSH-Schlüssel; Sicherheitsupdates von Debian automatisch, ohne Neustart. Anleitung: docs/usb-stick.md
<!-- SECTION:DESCRIPTION:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Geprüft in VMs (Installation, connect.sh, verschlüsseltes Netz, gemeinsame Adresse). Offen: Bau auf macOS und Installation auf den echten Geräten.
<!-- SECTION:NOTES:END -->
