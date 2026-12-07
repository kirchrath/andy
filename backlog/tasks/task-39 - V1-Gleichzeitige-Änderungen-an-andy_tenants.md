---
id: TASK-39
title: 'V1: Gleichzeitige Änderungen an andy_tenants'
status: To Do
assignee: []
created_date: '2026-12-07T13:30:17Z'
labels:
  - v1
  - klärung
dependencies: []
ordinal: 39000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
andy-admin (erster Owner, Löschen) und andy (Einladungen, siehe V1.md: Mitglieder in andy) ändern das Benutzerattribut andy_tenants durch Lesen und Zurückschreiben ohne Sperre; ändern beide gleichzeitig dasselbe Konto, kann eine Mitgliedschaft verloren gehen. Offen: ob und wie absichern (z. B. erneut lesen und prüfen, Wiederholen).
<!-- SECTION:DESCRIPTION:END -->
