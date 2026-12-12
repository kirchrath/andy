---
id: TASK-55
title: Ollama je Mandant im Betreiber-Bereich freischalten
status: Done
assignee: []
created_date: '2026-12-11T17:31:05Z'
updated_date: '2026-12-12T02:27:53Z'
labels:
  - v1
  - idee
dependencies: []
ordinal: 55000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Für den Betrieb im Internet (TASK-54) nutzen alle Mandanten einen Cloud-KI-Anbieter mit eigenem Schlüssel; Ollama (z. B. im Heimnetz des Betreibers) soll der Betreiber **je Mandant freischalten** können. Entscheidung des Betreibers: **ein Schalter in andy-admin**, die Adresse des Ollama-Servers trägt der Mandant in den KI-Einstellungen **frei** ein (auch private Adressen). Zu klären bei der Umsetzung: Zusammenspiel mit der Prüfung der Basisadresse (BaseUrlPolicy, Server erlaubt bisher nur öffentliche Adressen), Ereignis von andy-admin an andy (Kafka, kafka-api.yaml), Oberfläche in admin-frontend, Anzeige in den KI-Einstellungen (Ollama nur wählbar, wenn freigeschaltet), Tests. Bekanntes Risiko: Ein Mandant könnte Andy auf interne Adressen des Betreibers lenken (SSRF); bei Eigengebrauch angenommen, vor fremden Mandanten neu bewerten (TASK-15).
<!-- SECTION:DESCRIPTION:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Umgesetzt: Schalter ollamaAllowed je Mandant in andy-admin (Migration V3, API, Ereignis, Admin-Frontend), andy speichert ihn im Register (V5) und ServerBaseUrlPolicy erlaubt dann Ollama mit freier http(s)-Adresse; ohne Freigabe wird Ollama abgelehnt (auch für Mandanten, die es vorher mit öffentlicher Adresse nutzten). KI-Einstellungen zeigen einen Hinweis. Offen: SSRF-Risiko (TASK-15).
<!-- SECTION:NOTES:END -->
