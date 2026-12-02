# andy-ask

Service für **Fragen an Andy** (Port 7091, Produktion unter `/api/andy-ask`). Konventionen, Tech-Stack und Betrieb stehen in
[AGENTS.md](../AGENTS.md), Plan und Entscheidungen in [ASK.md](../ASK.md).

## Stand

Umgesetzt ist das **Lesemodell** (Stufe 2 aus ASK.md); Werkzeuge und KI, die API und die Oberfläche folgen.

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
