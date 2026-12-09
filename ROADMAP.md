# Roadmap

Reihenfolge und Stand von Andy. Die Arbeitsregeln stehen in [AGENTS.md](AGENTS.md); hier steht nur, was wann beauftragt
und umgesetzt ist. **Neue offene Aufgaben kommen in das Backlog** (`backlog/`, siehe
[AGENTS.md](AGENTS.md#aufgaben-backlogmd)).

**Phase: Version 1 umgesetzt, Version 0 abgelöst** (Schritt 10, TASK-33): Die Services der Version 0 (`andy-core`, `andy-task`,
`andy-alert`, `andy-note`, `andy-appointment`, `andy-project`, `andy-mail`, `andy-kafka`, `andy-graph`, `andy-platform`) sind entfernt, ihre
Geschichte steht in Git. Es gab keine Datenübernahme: Version 1 startet ohne Daten der Version 0. Neue Fachfunktionen nur mit ausdrücklichem
Auftrag.

**Version 1:** Reihenfolge der Umsetzung festgelegt, Schritte 1–10 als TASK-24 bis TASK-33 im Backlog (Details in
[V1.md](V1.md#umsetzung)). Schritte 1–9 sind umgesetzt (Rest siehe unten). Schritt 1 (Gerüst `andy`, TASK-24) und Schritt 2 (`andy-admin`, Mitgliedschaften, Einladungen, Audit mit Benutzer,
Löschantrag mit Frist; TASK-25) sind erledigt, der Export eines Mandanten ist offen (TASK-40); Schritt 8 (Frontend auf `andy`, E2E-Tests auf V1, TASK-31) ist erledigt (offen: E2E für Ziele und OAuth, TASK-44); Schritt 9 (lokale Ausgabe, TASK-32) ist zum Teil umgesetzt: 9a (nur `andy`), 9b (Mandanten lokal verwalten), die Hülle aus 9c (Hauptschlüssel im
Schlüsselbund), 9d (OAuth über Loopback mit PKCE) und 9e (lokale E2E); die Mandantenverwaltung im Frontend (Einstellungen → Mandanten, nur lokal; TASK-45 mit `openapi-local.yaml`) ist umgesetzt; jeder weitere Schritt nur mit ausdrücklichem
Auftrag.

Offene Aufgaben stehen im Backlog (`backlog/`), u. a. Installer der lokalen Ausgabe, lokales Markdown/WebDAV, Benachrichtigungen vom
Backend und Microsoft 365.

Bei offenen Punkten keine Entscheidungen eigenmächtig treffen, sondern Vorschläge zur Auswahl vorlegen (siehe
[Grundprinzip 3](AGENTS.md#grundprinzipien)).
