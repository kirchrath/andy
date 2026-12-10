---
id: TASK-20
title: 'Idee: Link in der Schnelleingabe'
status: Done
assignee: []
created_date: '2026-12-06T14:26:29Z'
updated_date: '2026-12-09T21:50:00Z'
labels:
  - v0
  - idee
dependencies: []
ordinal: 20000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Besteht die Eingabe nur aus einem Link, wird die Seite gelesen und ihr Inhalt analysiert.

Quelle: ROADMAP.md (Idee 13c)
<!-- SECTION:DESCRIPTION:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Umgesetzt: PageReader im Modul analysis; Eingabe, die nur ein Link ist, wird mit dem Seitentext analysiert (HostPolicy, nur HTML/Text, Größen- und Zeitlimit). Doku in andy/README.md.
<!-- SECTION:NOTES:END -->
