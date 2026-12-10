---
id: TASK-26
title: 'V1 Schritt 3: Analyse und Element-Typen'
status: Done
assignee: []
created_date: '2026-12-06T14:49:20Z'
updated_date: '2026-12-07T21:44:31Z'
labels:
  - v1
dependencies:
  - TASK-7
  - TASK-25
ordinal: 26000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
KI je Mandant, Aktionen je Mandant aktivierbar; Aufgabe (mit „Kritisch“), Termin, Notiz, Projekt-Vorschläge und Tags. Bewährter Code aus V0 wird gezielt kopiert.

Quelle: V1.md (Reihenfolge der Umsetzung)
<!-- SECTION:DESCRIPTION:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Entschieden: erst ein Typ ganz; Teilschritte a) task, b) analysis (manuelle Eingabe, KI je Mandant, nur Aufgaben), c) Typen aktivierbar, d) Termin, e) Notiz, f) Tags, g) Projekte (V1.md, Vorgehen in Schritt 3).

Entschieden für a): siehe V1.md „Aufgaben in andy (Schritt 3a)“ (nur aus der Analyse, Felder mit Herkunft, source MANUAL bzw. Art der Quelle ersetzt origin.source, alle Endpunkte außer Tags, Push). Manuelles Anlegen gibt es in V1 nicht.

Teilschritt a) erledigt: Modul task in andy (REST, Event andy_task_task, Push); AuditDto und ElementOriginDto in platform.api.

Entschieden für 3b: Teilschritte b1) Schlüssel, b2) KI-Einstellung je Mandant, b3) Analyse mit Planer/Arbeitern; Weg analysis → task per Event ohne Projection (V1.md).

Teilschritt b1) erledigt: TenantEncryption (AES-256-GCM, Datenschlüssel je Mandant im Register, Hauptschlüssel app.crypto.master-key).

Teilschritt b2) erledigt: KI-Einstellung je Mandant im Modul analysis (nur Owner, API-Key verschlüsselt, Basis-URL-Prüfung im Server).

Entschieden für 3b3: drei Commits (Eingaben, Weg nach task, Planer/Arbeiter mit KI), sourceId = ID der Eingabe (nicht eindeutig), keine Versionen, KI-Aufruf außerhalb der Transaktion, N=2; Details in V1.md „Analyse (Schritt 3b3)“.

3b3 erledigt: Eingaben (REST, Push, Retry), Weg zur Aufgabe per Event andy_analysis_task, Planer und Arbeiter mit KI (Lease, Backoff, Wiederholung). Entschieden für 3c: verschoben hinter d) und e); Tabelle element_type_setting mit Zeile nur bei Abweichung, alle aus = Planer überspringt, nur Owner (V1.md „Typen aktivierbar (Schritt 3c)“). Nächster Teilschritt: d) Termin.

Teilschritt d) erledigt: Modul appointment in andy (REST, Event andy_appointment_appointment, Push), Weg analysis → appointment per Event, Analyse fragt die KI je Typ einzeln (ElementExtractor).

Teilschritt e) erledigt: Modul note in andy (REST, Event andy_note_note, Push), Weg analysis → note per Event, dritter KI-Aufruf je Eingabe. Nächste Teilschritte: c) Typen aktivierbar, f) Tags, g) Projekte.

Teilschritt c) erledigt: Element-Typen je Mandant aktivierbar (nur Owner, disabled_element_type). Offen: f) Tags, g) Projekte.

f) Tags fertig: f1 Aufgaben, f2 Termine und Notizen, f3 Modul tag (lernt per Events, KnownTags in platform.api wegen Modulzyklus) und Analyse (Tags im Prompt). Offen: g) Projekte.

Schritt 3 vollständig umgesetzt (a–g inkl. g3b: KI ordnet Projekte zu bzw. schlägt neue vor).
<!-- SECTION:NOTES:END -->
