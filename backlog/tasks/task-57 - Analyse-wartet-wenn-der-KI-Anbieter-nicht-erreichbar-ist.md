---
id: TASK-57
title: Analyse wartet, wenn der KI-Anbieter nicht erreichbar ist
status: To Do
assignee: []
created_date: '2026-12-27T13:43:20Z'
labels:
  - v1
dependencies: []
ordinal: 57000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Entschieden am 27.12.2026: Ollama läuft auf einem Laptop im Heimnetz, der nicht immer erreichbar ist. Heute versucht das Modul analysis eine Eingabe höchstens 5-mal (app.analysis.max-attempts, Backoff ab 1 Minute); nach rund 15 Minuten ist sie FAILED und muss von Hand neu gestartet werden.

Ziel: Ist der Anbieter nicht erreichbar, bleiben die Eingaben liegen und werden analysiert, sobald er wieder antwortet; das zählt nicht als fehlgeschlagener Versuch. Fachliche Fehler (z. B. ungültiger Schlüssel, unbekanntes Modell) scheitern weiter wie bisher.

Zu klären: Abstand der Prüfungen, Anzeige im Frontend, Verhalten von „Fragen an Andy“.
<!-- SECTION:DESCRIPTION:END -->
