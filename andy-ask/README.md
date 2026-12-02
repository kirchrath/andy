# andy-ask

Service für **Fragen an Andy** (Port 7091, Produktion unter `/api/andy-ask`). Konventionen, Tech-Stack und Betrieb stehen in
[AGENTS.md](../AGENTS.md), Plan und Entscheidungen in [ASK.md](../ASK.md).

## Stand

Umgesetzt sind das **Lesemodell** und die **Werkzeuge der KI** samt Prompt (Stufen 2 und 3 aus ASK.md); die API (SSE) und die Oberfläche folgen.

## Lesemodell

```
andy_task_task, andy_note_note, andy_appointment_appointment, andy_alert_alert, andy_project_project (Kafka)
   ──► ask_element (Postgres)
```

Je aufgenommenem Element eine Zeile (`ask_element`): `kind` (`TASK`, `NOTE`, `APPOINTMENT`, `ALERT`, `PROJECT`), `area`, `title`,
`body` (Beschreibung, Zusammenfassung, Meldung), `status`, `active` (aktuell: offene Aufgabe, aktive Notiz, geplanter Termin,
offene oder bestätigte Warnung, aktives Projekt), `due_date` (Aufgabe), `start_date`/`end_date`/`all_day`/`location` (Termin; nach
`end_date` ist er vorbei), `project_id`, `tags`, `element_version` sowie Anlage- und Änderungszeit. Es zählt nur eine **neuere
Version**; ein abgelehntes Projekt wird entfernt.

Fehler werden je Topic über `andy_ask_<topic>_retry` wiederholt (Standard 10-mal, 10 s) und landen danach in `andy_ask_dlt`. Die
Event-DTOs werden aus den Kopien der `kafka-api.yaml` der Produzenten generiert (`src/main/resources/kafka-api/andy-<service>.yaml`).
Eine neue Consumer-Gruppe beginnt am Anfang der Topics und baut das Modell aus deren Historie neu auf.

## Fragen beantworten

`AskDomainService.ask` beantwortet die letzte Nachricht eines Gesprächs mit dem KI-Anbieter des Lebensbereichs (`andy-platform`,
`AreaChatClients`) und gibt die Antwort als Ereignisse (`AskEventDto`) an eine Senke: `text` (Antwortstück), `step` (was die KI
nachgeschlagen hat), `sources` (die zitierten Elemente), `proposal` (ein Vorschlag als Karte), `done`, `error` (`NOT_CONFIGURED`,
`NO_TOOL_SUPPORT`, `NO_ANSWER`, `FAILED`). Es gehen höchstens `app.ask.max-history` Nachrichten an die KI.

Die KI bekommt je Frage eine neue `AskTools`-Instanz, deren Bereich fest ist (die KI kann ihn nicht wählen):

| Werkzeug | Zweck |
|---|---|
| `searchElements` | Suchen mit Art, Text, Tag, Projekt, Zeitraum (`from`/`to`), Verlauf, Sortierung; liefert Gesamtzahl und die ersten `app.ask.max-results` Treffer mit gekürztem Text |
| `countElements` | zählt je Art, mit denselben Filtern |
| `getElement` | ein Element mit vollem Text |
| `listTags` | Tags des Bereichs |
| `proposeCreate`, `proposeCompleteTask`, `proposeReopenTask`, `proposeChangeTags`, `proposeSetProject` | zeigen eine Karte; **ändern nichts** |

Ohne `includeHistory` zählen nur **aktuelle** Elemente (offene Aufgaben, aktive Notizen, geplante Termine, die noch nicht vorbei
sind, offene oder bestätigte Warnungen, aktive Projekte). Datumsfilter beziehen sich auf die Fälligkeit einer Aufgabe, die
Zeitspanne eines Termins und die Anlage einer Notiz oder Warnung. Die Werkzeuge verweigern Aufrufe über `app.ask.max-tool-calls`;
die Antwort ist dann als gekürzt markiert. Inhalte der Elemente sind für die KI nur Daten, keine Anweisungen (Prompt
`prompts/ask.txt`).
