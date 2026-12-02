# Fragen an Andy (umgesetzt, Plan und Entscheidungen)

> Diese Datei hält die Entscheidungen fest (per Interview geklärt) und den Aufbau der Umsetzung. Sie wird **nur bei Fragen zu diesem
> Thema** gelesen. Alle sechs Stufen sind umgesetzt; Beschreibung des Betriebs: [andy-ask/README.md](andy-ask/README.md).

## Ziel

Andy Fragen stellen („Was ist nächste Woche fällig?“, „Was habe ich zum Umzug notiert?“). Die Frage wird per KI gedeutet und mit
den vorhandenen Daten beantwortet.

## Entscheidungen

| Thema | Entscheidung |
|---|---|
| **Ort** | Neuer Service **`andy-ask`** mit eigenem Schema (Port 7091). Services reden nur über Events miteinander, also baut er sein Lesemodell aus den Events. |
| **Datenzugriff** | **Werkzeug-Aufrufe** der KI (lesende Suchfunktionen), keine Einbettungen (RAG): exakt bei Zeiten und Zählen, läuft mit Ollama und Cloud-Modellen und braucht kein pgvector. Einbettungen bleiben eine mögliche Erweiterung. Die Textsuche ist ein `ILIKE` über Titel, Text und Tags (jedes Wort muss vorkommen), das genügt für die Datenmenge einer Person und kennt keine Sprache. |
| **Bereiche** | Eine Frage gilt für **genau einen Lebensbereich** (bei „Alle Bereiche“ ist Privat oder Beruflich zu wählen). Es gehen nur Daten dieses Bereichs an den KI-Anbieter dieses Bereichs; die Datentrennung bleibt streng. Eine bereichsübergreifende Antwort würde sie brechen und bräuchte eine eigene Freigabe. |
| **Bereichswahl** | Der aktuell oben gewählte Lebensbereich gilt; bei „Alle Bereiche“ ist Privat oder Beruflich zu wählen. Ein Wechsel startet einen neuen Chat. |
| **Oberfläche** | Eigene Seite „Fragen“ in der Navigation (kein Tastenkürzel, kein Seitenpanel). Chat mit Rückfragen, **Streaming (SSE)**, **Quellen als Links**, aufklappbar **„Wie gesucht wurde“**, Knopf **Antwort kopieren**. |
| **Verlauf** | **Nur in der Sitzung** (Fenster), nichts in der Datenbank; kein Verlaufsspeicher in `andy-ask`. Die letzten **10 Nachrichten** gehen als Kontext an die KI. |
| **Quellen (erste Version)** | Aufgaben, Notizen, Termine, Warnungen, Projekte. Nicht Roh-E-Mails und nicht noch nicht analysierte Eingaben. |
| **Zeitraum** | Standardmäßig Aktuelles; Historie (Erledigtes, Vergangenes) nur, wenn die Frage klar darauf zielt. |
| **Fragearten** | Fakten und Listen, Inhalte nachschlagen, Zusammenfassen. |
| **Aktionen** | Antworten **und Vorschläge**: neues Element anlegen, Aufgabe erledigen/wieder öffnen, Tags und Projekt ändern. Termine/Texte ändern gehört **nicht** dazu. Tags und Projekt gehen bei Aufgaben, Notizen, Terminen und Warnungen über deren vorhandene Endpunkte (Element laden, ändern, speichern); Erledigen/Öffnen nur bei Aufgaben. |
| **Bestätigung** | Vorschlag erscheint als **Karte mit Knopf, vorher bearbeitbar** („Übernehmen“/„Verwerfen“); danach Link zum Ergebnis. Nie automatisch. Bei **Anlegen** ist der bearbeitbare Teil ein **Satz** (wie die Schnelleingabe, die Analyse entscheidet Art, Titel und Datum); der Link führt zur Eingabe, das Element erscheint kurz danach. |
| **Ausführung** | Über bestehende Wege, vom Fenster mit dem Login des Nutzers: Anlegen wie eine Texteingabe (Event an die Analyse), Erledigen/Tags/Projekt über die vorhandenen REST-Endpunkte der Elementdienste. **`andy-ask` schreibt selbst nie.** |
| **Ohne KI** | Hat der Anbieter keine Werkzeugaufrufe oder ist keiner eingerichtet: klare Meldung mit Link zu den Einstellungen, kein Fallback. |
| **Zeitzone** | `app.ask.time-zone` (Standard `Europe/Berlin`) entscheidet, was „heute“ und „nächste Woche“ ist; Daten gehen in dieser Zone an die KI. |
| **Grenzen** | Max. **8** Werkzeugaufrufe pro Frage (der Rest wird verweigert, zusätzlich beendet der `ToolCallingManager` die Frage nach 4 weiteren), **50** Treffer pro Suche (Texte auf ca. 500 Zeichen gekürzt), **10** Nachrichten Kontext; per Konfiguration änderbar. Danach antwortet Andy mit dem Gefundenen und sagt, dass gekürzt wurde. |
| **Sprache/Ton** | Sprache der Frage (Deutsch/Englisch), sachlich-knapp, Listen wo sinnvoll. |
| **Schutz vor Injection** | Inhalte aus Daten werden im Prompt als reine Daten markiert; Vorschläge laufen nur über Karten. |
| **Vorgehen** | Ein PR, jede Stufe ein eigener Commit; Stufe 1 zuerst. |

## Aufbau (Teilstufen, je ein Commit auf einem eigenen Branch)

1. **KI geteilt (`andy-platform`):** `AiProviders`, `ChatModelFactory` und die Anbieter-Konfiguration ziehen aus `andy-core` in die
   Plattform. Server: Konfiguration wie bisher. Lokal: Einstellungen in einem gemeinsamen Schema `andy_ai` (Schreiben über
   `andy-core`, Lesen durch alle KI-Services); die Hülle übergibt API-Schlüssel an alle Services, die die KI nutzen (`core`, `ask`).
2. **Lesemodell in `andy-ask`:** liest die Events der vier Element-Services und von `andy-project` und speichert je Element Bereich,
   Titel, Text, Status, Zeiten, Tags und Projekt, dazu Volltextindex. Baut sich wie `andy-graph` aus dem Log (lokal) bzw. ab dem
   frühesten Offset (Kafka) neu auf.
3. **Werkzeuge und Prompt (umgesetzt):** `AskTools` (je Frage eine Instanz, der Bereich ist fest gesetzt und nie Parameter), `AskDomainService` (Spring AI 2: der `ToolCallAdvisor` des `ChatClient` führt die Werkzeuge aus, wir geben ihm einen `ToolCallingManager` mit Obergrenze), Prompt `prompts/ask.txt`. Ursprünglich: Suchen und Filtern von Aufgaben, Notizen, Terminen und Warnungen (Text, Tags, Status, Zeitraum, Projekt),
   Projekte listen, Einzelheiten holen, zählen. **Der Bereich wird vom Service fest gesetzt**, die KI kann ihn nicht wählen.
   Der Prompt nennt das heutige Datum und die Sprache der Oberfläche, verlangt Quellenmarken und „weiß ich nicht“, wo die Daten
   nichts hergeben. Ergebnisgrößen und Zahl der Werkzeugaufrufe sind begrenzt.
4. **API:** zustandslos: `POST /ask` mit Bereich und den letzten Nachrichten liefert die Antwort als SSE (Textteile, Quellen,
   Suchschritte, Vorschlagskarten als strukturierte Ereignisse). Vorschlags-Werkzeuge schreiben nichts, sie liefern nur eine Karte.
5. **Oberfläche:** Seite „Fragen“ (Chat im Fenster, Eingabe, Antwort im Strom, Quellenlinks, „Wie gesucht wurde“, Kopieren,
   bearbeitbare Vorschlagskarten, die beim Übernehmen die bestehenden Endpunkte aufrufen; Hinweis ohne KI-Einstellung).
6. **Betrieb:** Image, Swarm-Stack, Traefik, Kafka-Rechte, `setup.sh`, E2E-Umgebung; Aufnahme in `andy-local` und das Gateway
   (`HttpProxy` muss den Datenstrom durchreichen). Der KI-Stub des E2E muss Werkzeugaufrufe beherrschen.

## Risiken

- **Kleine lokale Modelle** sind bei Werkzeugaufrufen oft schwach; die Qualität hängt am gewählten Modell.
- **Prompt-Injection:** Notizen sind Fremdtexte und können Anweisungen enthalten. Die Werkzeuge lesen nur; Vorschläge brauchen immer Ihre
  Bestätigung auf der Karte (die Sie vorher sehen und ändern können). Nichts verlässt den Bereich.
- **Kosten:** Jede Frage braucht bei Cloud-Anbietern mehrere Aufrufe wegen der Werkzeuge.

## Offen

- Roh-E-Mails und noch nicht analysierte Eingaben als Quelle (später).
- Termine/Texte per Vorschlag ändern (bewusst ausgenommen).
- Persistenter Verlauf (bewusst ausgenommen, später möglich).
