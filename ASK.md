# Fragen an Andy (Entwurf, noch nicht umgesetzt)

> **Entwurf, ein zukünftiges TODO (TASK-19).** Diese Datei hält Plan und Entscheidungen fest, damit sie nicht verloren gehen. Sie wird
> **nur bei Fragen zu diesem Thema** gelesen. Nichts hiervon ist ohne ausdrücklichen Auftrag umzusetzen. Sie beschreibt Version 1
> (Service `andy`); der frühere Plan mit einem Service `andy-ask` entfällt.

## Ziel

Andy Fragen stellen („Was ist nächste Woche fällig?“, „Was habe ich zum Umzug notiert?“). Die Frage wird per KI gedeutet und mit den
vorhandenen Daten des Mandanten beantwortet.

## Entscheidungen

| Thema | Entscheidung |
|---|---|
| **Ort** | Neues Modul **`ask`** im Service `andy` (Paket `de.kirchrath.andy.ask`), Daten je Mandant im Mandantenschema. |
| **Datenzugriff** | **Lesemodell aus den Events wie im Modul `graph`:** `ask` speichert je Element Typ, Titel, Text, Status, Zeiten, Tags und Projekt, gespeist aus den vorhandenen Element-Events, Suche per `ILIKE` in PostgreSQL. Keine Änderung an den anderen Modulen (sie dürfen nur über `api` und Ereignisbus aufeinander zugreifen). |
| **KI-Zugriff** | **Werkzeug-Aufrufe** der KI (lesende Suchfunktionen), keine Einbettungen (RAG): exakt bei Zeiten und Zählen, läuft mit Ollama und Cloud-Modellen und braucht kein pgvector. Einbettungen bleiben eine mögliche Erweiterung. |
| **KI-Anbieter** | Der Anbieter des **Mandanten** (Einstellung im Modul `analysis`, `ChatModelFactory`); Daten gehen nur an ihn. Ohne Einstellung zeigt die Oberfläche einen Hinweis. |
| **Oberfläche** | **Chat mit gespeichertem Verlauf**: Seite „Fragen“, Rückfragen, Antwort im **Datenstrom (SSE)**, Quellen als Links zu den Detailseiten. |
| **Quellen (erste Version)** | Die fertigen Elemente: Aufgaben, Notizen, Termine, Verträge, Rechnungen, Projekte (Einkauf folgt, sobald er Events hat). Nicht die Roh-E-Mails und nicht Eingaben, die noch nicht analysiert sind. |
| **Nur lesen** | Andy beantwortet nur; über den Chat wird nichts angelegt oder geändert. |
| **Wer sieht was** | Eine Unterhaltung gehört dem Mitglied, das sie führt; die Daten sind die des Mandanten (wie in den Listen). |

## Aufbau (Teilstufen, je ein Commit)

1. **Lesemodell (erledigt):** Tabelle `ask_item` im Mandantenschema (Art, Titel, Text, Status, Zeitpunkt, Projekt, Tags; Suche per `ILIKE`,
   kein eigener Volltextindex); Handler für die Events von task, note, appointment, contract, invoice, project (Einkauf hat keine Events
   und fehlt in der ersten Version). Beim Start baut `AskRebuildRunner` leere Bestände aus den `…EventSource`-Schnittstellen der Module
   (`app.ask.rebuild-on-start`), wie beim Graph.
2. **Werkzeuge und Prompt (erledigt):** Suchen und Filtern (Text, Typ, Tags, Status, Zeitraum, Projekt), Einzelheiten holen, zählen, Projekte
   listen. Der Prompt nennt das heutige Datum und die Sprache der Oberfläche, verlangt Quellenmarken und „weiß ich nicht“, wo die Daten
   nichts hergeben. Ergebnisgrößen und Zahl der Werkzeugaufrufe sind begrenzt.
3. **API (erledigt):** Unterhaltungen anlegen, auflisten, laden, löschen (`/t/{tenantId}/conversations`); Nachricht senden liefert die Antwort als
   SSE. Verlauf und Quellen liegen in der Datenbank, die letzten Beiträge gehen als Kontext mit.
4. **Oberfläche (erledigt):** Seite „Fragen“ (Liste der Unterhaltungen, Eingabe, Antwort im Strom, Quellenlinks, Hinweis ohne KI-Einstellung).
5. **Betrieb (erledigt, E2E-Test `e2e/tests/ask.spec.ts` noch nicht gelaufen):** SSE durch Traefik und das Gateway der lokalen Ausgabe (`HttpProxy` muss den Datenstrom durchreichen); der KI-Stub der
   E2E-Tests muss Werkzeugaufrufe beherrschen.

## Risiken

- **Kleine lokale Modelle** sind bei Werkzeugaufrufen oft schwach; die Qualität hängt am gewählten Modell.
- **Prompt-Injection:** Notizen und Mails sind Fremdtexte und können Anweisungen enthalten. Die Werkzeuge sind nur lesend; schlimmstenfalls
  wird eine Antwort schief, es wird nichts geändert und nichts verlässt den Mandanten.
- **Kosten:** Jede Frage braucht bei Cloud-Anbietern mehrere Aufrufe wegen der Werkzeuge.

## Offen

- Roh-E-Mails und noch nicht analysierte Eingaben als Quelle (später).
- Einkauf im Lesemodell (braucht Events oder eine `…EventSource`).
