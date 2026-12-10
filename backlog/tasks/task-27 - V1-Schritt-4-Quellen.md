---
id: TASK-27
title: 'V1 Schritt 4: Quellen'
status: Done
assignee: []
created_date: '2026-12-06T14:49:21Z'
updated_date: '2026-12-09T19:22:12Z'
labels:
  - v1
dependencies:
  - TASK-9
  - TASK-11
  - TASK-26
ordinal: 27000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
E-Mail per IMAP und OAuth, Kalender, Aufgaben und Notizen aus CalDAV, Google, Microsoft 365 und Markdown; Mandant je Quelle; Abruf jede Minute mit Delta; persönliche Benachrichtigungen bei Fehlern.

Quelle: V1.md (Reihenfolge der Umsetzung)
<!-- SECTION:DESCRIPTION:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
4a1 erledigt: Modul source (Konto IMAP, REST je Mitglied, Host-Regel). Offen: 4a2 Verbindungstest + Abruf (braucht spring-boot-starter-mail und jsoup, nicht im lokalen Maven-Repo: Build einmal online), 4a3 Benachrichtigungen, weitere Quelltypen.

4a2 erledigt: Verbindungstest, Abruf (UID-Delta, max. 50/Abruf), Herkunft MAIL mit originSourceId. Offen: 4a3 Benachrichtigungen, weitere Quelltypen (OAuth-Mail, CalDAV, Google, Microsoft, Markdown), Backoff bei Fehlern, TASK-42 Anhänge.

4a3 erledigt: Modul notification (REST + Push-Signal), Quelle neu verbinden bei Anmeldefehler sofort bzw. nach 5 Fehlern. Offen: Benutzerziel /user/queue mit Frontend (TASK-31), Backoff beim Abruf, weitere Quelltypen.

4b umgesetzt: CalDAV-Quelle für Termine (VEVENT) und Aufgaben (VTODO), sync-collection, Revisionen, direkte Events an appointment/task. Offen: OAuth-Mail (Gmail/Microsoft), Google/Microsoft 365/Markdown-Quellen, Backoff/429, TASK-42 Anhänge, TASK-43 Serien neu auflösen.

4c umgesetzt: Backoff (exponentiell, max. 1 Std., next_attempt in source_cursor) und 429/Retry-After bei CalDAV. Offen: OAuth-Mail, Google/Microsoft 365, Markdown.

4d umgesetzt: OAuth-Mail Gmail/Microsoft (Authorization Code, signierter State, Refresh-Token verschlüsselt, XOAUTH2). Offen: Google/Microsoft-365-Kalender, Markdown-Quelle.

4e umgesetzt: Google-/Microsoft-365-Kalender (Termine und Aufgaben, Hauptkalender, Zeitfenster plus Inhalts-Hash je Eintrag). 4f umgesetzt: Markdown-Quelle (Git per JGit, Inhalts-Hash, Eingabe an die KI); offen: Branch/Unterordner wählbar.

Abgeschlossen; Reste als eigene Aufgaben (Markdown lokal, /user/queue, Microsoft 365).
<!-- SECTION:NOTES:END -->
