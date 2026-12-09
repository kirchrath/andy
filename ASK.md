# Fragen an Andy (Entwurf, noch nicht umgesetzt)

> **Hinweis:** Die in diesem Dokument genannten Services der Version 0 (`andy-core`, `andy-task`, `andy-platform` usw.) sind entfernt; ihre Aufgaben übernimmt der Service `andy` ([andy/README.md](andy/README.md)). Namen und Pfade hier sind historisch.

> **Entwurf, ein zukünftiges TODO.** Diese Datei hält Plan und Entscheidungen fest, damit sie nicht verloren gehen. Sie wird **nur bei
> Fragen zu diesem Thema** gelesen. Nichts hiervon ist ohne ausdrücklichen Auftrag umzusetzen.

## Ziel

Andy Fragen stellen („Was ist nächste Woche fällig?“, „Was habe ich zum Umzug notiert?“). Die Frage wird per KI gedeutet und mit
den vorhandenen Daten beantwortet.

## Entscheidungen

| Thema | Entscheidung |
|---|---|
| **Ort** | Neuer Service **`andy-ask`** mit eigenem Schema (Port 7091). Services reden nur über Events miteinander, also baut er sein Lesemodell aus den Events. |
| **Datenzugriff** | **Werkzeug-Aufrufe** der KI (lesende Suchfunktionen), keine Einbettungen (RAG): exakt bei Zeiten und Zählen, läuft mit Ollama und Cloud-Modellen und braucht kein pgvector. Einbettungen bleiben eine mögliche Erweiterung; für freie Textfragen gibt es die PostgreSQL-Volltextsuche. |
| **Bereiche** | Eine Frage gilt für **genau einen Lebensbereich** (bei „Alle Bereiche“ ist Privat oder Beruflich zu wählen). Es gehen nur Daten dieses Bereichs an den KI-Anbieter dieses Bereichs; die Datentrennung bleibt streng. Eine bereichsübergreifende Antwort würde sie brechen und bräuchte eine eigene Freigabe. |
| **Oberfläche** | **Chat mit gespeichertem Verlauf**: Seite „Fragen“, Rückfragen, Antwort im Datenstrom (SSE), Quellen als Links zu den Detailseiten. |
| **Quellen (erste Version)** | Die fertigen Elemente: Aufgaben, Notizen, Termine, Warnungen, Projekte. Nicht die Roh-E-Mails und nicht Eingaben, die noch nicht analysiert sind. |
| **Nur lesen** | Andy beantwortet nur; über den Chat wird nichts angelegt oder geändert. |

## Aufbau (Teilstufen, je ein Commit auf einem eigenen Branch)

1. **KI geteilt (`andy-platform`):** `AiProviders`, `ChatModelFactory` und die Anbieter-Konfiguration ziehen aus `andy-core` in die
   Plattform. Server: Konfiguration wie bisher. Lokal: Einstellungen in einem gemeinsamen Schema `andy_ai` (Schreiben über
   `andy-core`, Lesen durch alle KI-Services); die Hülle übergibt API-Schlüssel an alle Services, die die KI nutzen (`core`, `ask`).
2. **Lesemodell in `andy-ask`:** liest die Events der vier Element-Services und von `andy-project` und speichert je Element Bereich,
   Titel, Text, Status, Zeiten, Tags und Projekt, dazu Volltextindex. Baut sich wie `andy-graph` aus dem Log (lokal) bzw. ab dem
   frühesten Offset (Kafka) neu auf.
3. **Werkzeuge und Prompt:** Suchen und Filtern von Aufgaben, Notizen, Terminen und Warnungen (Text, Tags, Status, Zeitraum, Projekt),
   Projekte listen, Einzelheiten holen, zählen. **Der Bereich wird vom Service fest gesetzt**, die KI kann ihn nicht wählen.
   Der Prompt nennt das heutige Datum und die Sprache der Oberfläche, verlangt Quellenmarken und „weiß ich nicht“, wo die Daten
   nichts hergeben. Ergebnisgrößen und Zahl der Werkzeugaufrufe sind begrenzt.
4. **API:** Unterhaltungen anlegen, auflisten, laden, löschen; Nachricht senden liefert die Antwort als SSE. Verlauf und Quellen
   liegen in der Datenbank, die letzten Beiträge gehen als Kontext mit.
5. **Oberfläche:** Seite „Fragen“ (Liste der Unterhaltungen, Eingabe, Antwort im Strom, Quellenlinks, Hinweis ohne KI-Einstellung,
   Bereichswahl bei „Alle Bereiche“).
6. **Betrieb:** Image, Swarm-Stack, Traefik, Kafka-Rechte, `setup.sh`, E2E-Umgebung; Aufnahme in `andy-local` und das Gateway
   (`HttpProxy` muss den Datenstrom durchreichen). Der KI-Stub des E2E muss Werkzeugaufrufe beherrschen.

## Risiken

- **Kleine lokale Modelle** sind bei Werkzeugaufrufen oft schwach; die Qualität hängt am gewählten Modell.
- **Prompt-Injection:** Notizen und Mails sind Fremdtexte und können Anweisungen enthalten. Die Werkzeuge sind nur lesend; schlimmstenfalls
  wird eine Antwort schief, es wird nichts geändert und nichts verlässt den Bereich.
- **Kosten:** Jede Frage braucht bei Cloud-Anbietern mehrere Aufrufe wegen der Werkzeuge.

## Offen

- Roh-E-Mails und noch nicht analysierte Eingaben als Quelle (später).
- Ob der Umbau von Punkt 1 vorab als eigene Teilstufe abgeschlossen wird (empfohlen, er ändert auch `andy-core`).
