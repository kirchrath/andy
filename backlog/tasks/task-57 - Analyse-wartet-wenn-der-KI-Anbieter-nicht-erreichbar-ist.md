---
id: TASK-57
title: Analyse wartet, wenn der KI-Anbieter nicht erreichbar ist
status: Done
assignee: []
created_date: '2026-12-27T13:43:20Z'
updated_date: '2026-12-27T14:25:27Z'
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

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Umgesetzt: AiReachability prüft den Anbieter vor der Analyse und nach einem Fehler; ist er nicht erreichbar, warten alle fälligen Eingaben (waitingForAi, Migration V44) und werden jede Minute erneut versucht, ohne einen Versuch zu verbrauchen. Gilt für alle Anbieter. Die Eingabeliste zeigt „Wartet: KI nicht erreichbar“. „Fragen an Andy“ ist unverändert und meldet den Fehler sofort. Nicht mit einem echten Ollama geprüft.
<!-- SECTION:NOTES:END -->
