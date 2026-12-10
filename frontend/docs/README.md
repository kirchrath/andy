# Frontend – Aufbau der Anwendung

> **Hinweis:** Die in diesem Dokument genannten Services der Version 0 (`andy-core`, `andy-task`, `andy-platform` usw.) sind entfernt; ihre Aufgaben übernimmt der Service `andy` ([andy/README.md](../../andy/README.md)). Namen und Pfade hier sind historisch.

Visuelle Planung für Schritt 6 (Frontend: Seite für die manuelle Eingabe). Die Wireframes zeigen Aufbau und
Verhalten, nicht das endgültige Aussehen: Farben, Schriften und Icons sind dort nur Platzhalter.

## Wireframes

| Ansicht | Datei |
|---|---|
| Desktop, Navigation ausgeklappt | [desktop-expanded.svg](desktop-expanded.svg) |
| Desktop, Navigation eingeklappt (Icon-Leiste mit Tooltip) | [desktop-collapsed.svg](desktop-collapsed.svg) |
| Smartphone, Navigation geschlossen | [mobile-closed.svg](mobile-closed.svg) |
| Smartphone, Navigation als Overlay geöffnet | [mobile-open.svg](mobile-open.svg) |
| Platzhalter für Bereiche, die es noch nicht gibt | [placeholder.svg](placeholder.svg) |
| Logo: A mit Haken im Quadrat | [logo.svg](logo.svg) |

![Desktop, Navigation ausgeklappt](desktop-expanded.svg)

## Festgelegt

### Grundaufbau

- **Kopfzeile** über die volle Breite: links „Andy“ mit Logo (führt zur Startseite), rechts der
  Sprachumschalter **DE/EN** und das **Benutzermenü** (Name aus Keycloak, „Abmelden“).
- **Navigation links** unter der Kopfzeile, daneben der Inhalt (zentriert, max. ca. 720 px breit).

### Navigation

- Einträge: **Schnelleingabe** (Startseite), darunter unter „Bereiche“ alle geplanten Bereiche:
  Aufgaben, Termine, Einkauf & Haushalt, Finanzen & Verträge, Monitoring.
- Bereiche, die es noch nicht gibt, tragen die Markierung **„bald“** und führen auf eine Platzhalter-Seite.
- **Ausgeklappt** (256 px): Icon und Text. **Eingeklappt** (64 px): nur Icons, der Name erscheint als
  **Tooltip** beim Überfahren bzw. bei Fokus; „bald“ wird zu einem Punkt am Icon.
- Umschalten über den Eintrag „Einklappen“/„Ausklappen“ am unteren Rand der Navigation. Der Zustand wird
  im Browser gemerkt.
- **Smartphone (bis 768 px):** Die Navigation ist ausgeblendet. Der **Burger-Button** in der Kopfzeile öffnet sie
  als **Overlay** über dem Inhalt (mit abgedunkeltem Hintergrund). Nach einer Auswahl, einem Klick auf den
  Hintergrund oder mit Escape schließt sie sich wieder.

### Startseite: Schnelleingabe

- Überschrift „Was steht an?“ mit kurzer Erklärung.
- **Freitextfeld** (Pflicht, höchstens 10.000 Zeichen) mit Zeichenzähler. Ein leeres Feld wird beim Absenden
  mit einem Hinweis am Feld abgelehnt.
- **Typ-Hinweis** (`typeHint`) als Chips mit Icon: „Automatisch“ (vorausgewählt), Aufgabe, Termin, Rechnung,
  Vertrag, Warnung, Notiz.
- **Absenden** per Button oder Strg + Enter. Danach wird das Feld geleert und der Typ-Hinweis auf „Automatisch“
  zurückgesetzt.
- **Rückmeldung (Variante B):** Unter dem Formular die Liste **„Letzte Eingaben“** mit Text, Zeitpunkt, Status
  (Wird analysiert / Analysiert / Fehlgeschlagen) und den daraus entstandenen Elementen. Eine neue Eingabe
  erscheint sofort oben mit „Wird analysiert“.
  Voraussetzung ist ein **List-Endpunkt in `andy-core`** (Schritt 5).

### Sprache

- Alle Texte über react-i18next in Deutsch und Englisch; der Umschalter in der Kopfzeile wechselt sofort.

## Entschieden in Schritt 6a

- Farben wie im Wireframe: Hintergrund **`#f3f4f6`**, Primärfarbe **`#4a5260`** (dunkles Grau); kräftige Farbe nur für
  Highlights: Petrol **`#1f7a8c`**. Schriften **Inter** und **Space Grotesk** (Überschriften).
- Icons aus **lucide-react**; das Logo bleibt das eigene SVG.
- Dunkler Modus automatisch nach Geräteeinstellung.
- Routen: `/`, `/tasks`, `/calendar`, `/shopping`, `/finance`, `/monitoring`.
- Navigation ausgeklappt 256 px; Einträge in 14 px, damit lange Namen neben „bald“ passen.

## Entschieden in Schritt 6c

- Die Liste „Letzte Eingaben“ aktualisiert sich per **Push-Signal** von `andy-core` (STOMP über WebSocket, Topic
  `/topic/inbound-events`, bis Schritt 8 `/topic/inbound-events/manual`); sie zeigt die 10 neuesten Eingaben, „Mehr laden“ lädt je 10 weitere nach.
- Zeitangaben relativ („vor 12 Min.“), das genaue Datum mit Uhrzeit als Tooltip.

## Aufgaben (Schritt 7a-3)

Visuelle Planung der Seiten für `andy-task`.

| Ansicht | Datei |
|---|---|
| Liste (Desktop) | [tasks-desktop.svg](tasks-desktop.svg) |
| Details und Bearbeiten (Desktop, mit Konflikt-Hinweis) | [task-detail-desktop.svg](task-detail-desktop.svg) |
| Liste (Smartphone) | [tasks-mobile.svg](tasks-mobile.svg) |
| Details und Bearbeiten (Smartphone) | [task-detail-mobile.svg](task-detail-mobile.svg) |

![Aufgaben, Liste](tasks-desktop.svg)

### Liste (`/tasks`)

- Navigation: „Aufgaben“ verliert die Markierung „bald“.
- Überschrift „Aufgaben“ mit kurzer Erklärung, darunter der Umschalter **Offen** (Standard) / **Erledigt** / **Alle**
  und rechts die Anzahl.
- Je Aufgabe: **Checkbox** zum Erledigen bzw. Wieder öffnen direkt in der Liste, Titel, Fälligkeit
  („fällig 01.12., 10:00“, „ohne Fälligkeit“), Priorität als Markierung und ein Pfeil zur Detailseite (ganze Zeile
  klickbar).
- Sortierung wie im Backend: Fälligkeit aufsteigend, ohne Fälligkeit zuletzt.
- Je 20 Einträge, **„Mehr laden“** lädt weitere.
- Aktualisierung per **Push-Signal** von `andy-task` (`/topic/tasks`), z. B. wenn eine neue Aufgabe aus der
  Schnelleingabe entsteht.

### Details und Bearbeiten (`/tasks/:id`)

- Zurück-Link „Aufgaben“, Titel als Überschrift, Status (Offen/Erledigt) und Version/letzte Änderung.
- Button **„Erledigen“** bzw. **„Wieder öffnen“** rechts neben der Überschrift (Smartphone: darunter).
- Formular: **Titel** (Pflicht, max. 500), **Beschreibung** (max. 10.000), **Fälligkeit**, **Priorität**
  (Niedrig/Normal/Hoch als Chips). **„Speichern“** sendet `PUT /tasks/{id}` mit der geladenen `version`,
  **„Verwerfen“** setzt das Formular zurück.
- **Konflikt (409):** Hinweis über dem Formular „Die Aufgabe wurde inzwischen geändert. Deine Eingaben sind nicht
  gespeichert.“ mit **„Neu laden“**.
- Karte **Herkunft**: „Aus der Schnelleingabe erkannt“, bei bearbeiteten Aufgaben der Hinweis, dass neue
  Analyse-Ergebnisse sie nicht mehr überschreiben, sowie Anlage- und Änderungszeitpunkt.

### Entschieden

- **Fälligkeit:** Datum und optionale Uhrzeit. Ohne Uhrzeit wird 00:00 Ortszeit gespeichert und in der Anzeige
  weggelassen („fällig 05.12.“).
- **Überfällig** (Fälligkeit vor heute bzw. vor jetzt bei gesetzter Uhrzeit, nur offene Aufgaben): Text und Icon in
  **Orange `#d9822b`**, fett.
- Priorität **„Hoch“** als Petrol-Markierung (`#1f7a8c`), „Normal“ und „Niedrig“ grau.

### Technik

- Eigener API-Wrapper `src/api/andy-task/` aus `andy-task/openapi.yaml`, Basis-URL `VITE_ANDY_TASK_URL`
  (lokal `http://localhost:7082`, sonst `/api/andy-task`).
- Stores `TaskListStore` und `TaskStore` (Details/Bearbeiten) im `RootStore`.
- E2E: Schnelleingabe → Aufgabe erscheint per Push in der Liste → bearbeiten → erledigen.

## Warnungen und Notizen (Schritt 7b)

| Ansicht | Datei |
|---|---|
| Warnungen, Liste (Desktop / Smartphone) | [alerts-desktop.svg](alerts-desktop.svg), [alerts-mobile.svg](alerts-mobile.svg) |
| Warnung, Details (Desktop) | [alert-detail-desktop.svg](alert-detail-desktop.svg) |
| Notizen, Liste (Desktop / Smartphone) | [notes-desktop.svg](notes-desktop.svg), [notes-mobile.svg](notes-mobile.svg) |
| Notiz, Details und Bearbeiten (Desktop) | [note-detail-desktop.svg](note-detail-desktop.svg) |

- **Navigation:** Aufgaben, **Notizen** (`/notes`), Termine, Einkauf & Haushalt, Finanzen & Verträge, Monitoring,
  **Warnungen** (`/alerts`).
- **Warnungen – Liste:** Umschalter Aktiv (offen + bestätigt, Standard) / Offen / Bestätigt / Behoben / Alle (auf dem
  Smartphone horizontal scrollbar); je Warnung Schwere, Titel, betroffenes System, Eingang (relativ), Status und bei
  offenen Warnungen der Button **„Bestätigen“** direkt in der Zeile. Sortierung: schwerste zuerst, dann neueste.
- **Schwere:** Kritisch in Orange (`#d9822b`), Warnung in Petrol (`#1f7a8c`), Info grau.
- **Warnung – Details:** Inhalte nur lesen (keine Bearbeitung); Aktionen je Status: offen → „Bestätigen“ und
  „Als behoben“, bestätigt → „Als behoben“ und „Wieder öffnen“, behoben → „Wieder öffnen“. Karte „Herkunft“ mit Eingang,
  Bestätigt und Behoben.
- **Notizen – Liste:** Umschalter Aktiv (Standard) / Archiviert / Alle; Titel, Zusammenfassung (zwei Zeilen),
  Eingang und „bearbeitet“; neueste zuerst.
- **Notiz – Details:** Formular mit Titel und Zusammenfassung (beide Pflicht), Speichern mit `version`
  (Konflikt-Hinweis mit „Neu laden“), Verwerfen, „Archivieren“ bzw. „Wiederherstellen“.
- Beide Listen aktualisieren sich per Push (`/topic/alerts`, `/topic/notes`).

## Termine (Schritt 7c)

| Ansicht | Datei |
|---|---|
| Termine, Liste (Desktop / Smartphone) | [appointments-desktop.svg](appointments-desktop.svg), [appointments-mobile.svg](appointments-mobile.svg) |
| Termine, Monat (Desktop / Smartphone) | [appointments-month-desktop.svg](appointments-month-desktop.svg), [appointments-month-mobile.svg](appointments-month-mobile.svg) |
| Termin, Details und Bearbeiten (Desktop) | [appointment-detail-desktop.svg](appointment-detail-desktop.svg) |

- **Route:** `/calendar` (Navigation „Termine“), Details unter `/calendar/:id`.
- **Zwei Ansichten:** Liste (Standard) und Monat; Umschalter rechts in der Werkzeugleiste, die Wahl wird im
  `localStorage` gemerkt (`andy.appointments.view`).
- **Liste:** Umschalter Kommend (Standard) / Vergangen / Alle; nach Tagen gruppiert mit Überschrift („Heute, …“,
  „Morgen, …“, sonst Wochentag und Datum). Je Termin Zeit (`10:00–11:00`, nur Beginn, „ganztägig“), Titel, Ort.
  Kommend früheste zuerst, Vergangen späteste zuerst; „Mehr laden“ wie in den anderen Listen.
- **Kommend/Vergangen** entscheidet das **effektive Ende**: laufende Termine zählen als kommend.
- **Mehrtägige Termine** erscheinen an jedem Tag („Tag 2 von 5“; erster Tag „ab 18:00“, letzter „bis 10:00“,
  dazwischen „ganztägig“). In „Kommend“ beginnen laufende Termine erst bei heute.
- **Ganztägige Termine:** Beginn 00:00 Ortszeit, `end` = letzter Tag (00:00).
- **Abgesagte Termine** bleiben sichtbar: durchgestrichen und mit Tag „abgesagt“.
- **Monat:** Woche beginnt am Montag; Monat vor/zurück und „Heute“; heute in Petrol hervorgehoben. Ein Termin im Raster
  führt zu seinen Details; ein Klick auf die Tageszahl zeigt die Termine des Tages unterhalb des Rasters. Auf dem
  Smartphone Punkte statt Titeln. Geladen wird über `GET /appointments/range` (alle Termine, die den Monat berühren).
- **Termin – Details:** Formular mit Titel (Pflicht), „Ganztägig“, Beginn (Datum + Uhrzeit, Pflicht), Ende bzw.
  letzter Tag (optional, nicht vor Beginn), Ort, Beschreibung; Speichern mit `version` (Konflikt-Hinweis mit
  „Neu laden“), Verwerfen, „Absagen“ bzw. „Wiederherstellen“. Karte „Herkunft“ mit Angelegt, Geändert und Abgesagt.
- **Fällige Aufgaben:** Beide Ansichten zeigen zusätzlich die Aufgaben mit Fälligkeit (Symbol, Marke „Aufgabe“, Link
  zur Aufgabe; erledigte durchgestrichen mit „Aufgabe erledigt“; ohne Uhrzeit „fällig“). Am Tag stehen sie nach den
  Terminen. Geladen über `GET /tasks/due` (Liste: 365 Tage voraus bei „Kommend“, zurück bei „Vergangen“, beides bei
  „Alle“; Monat: der angezeigte Monat). Bereichs- und Projektfilter gelten auch für sie. Kein eigenes Wireframe: die
  Einträge nutzen das Aussehen der Termine in zurückgenommenem Grau.
- Beide Ansichten aktualisieren sich per Push (`/topic/appointments` und für Aufgaben `/topic/tasks`).

## E-Mails in „Letzte Eingaben“ (Schritt 8)

- Die Liste zeigt Eingaben **aller Quellen** (`GET /inbound-events`), neueste zuerst.
- Eine E-Mail erscheint mit Mail-Icon, **Betreff** (fett; ohne Betreff „(ohne Betreff)“) und darunter klein dem
  **Absender**; Zeitpunkt, Status und entstandene Elemente wie bei manuellen Eingaben. Kein eigener Bereich für
  E-Mails.

## Lebensbereiche

| Ansicht | Datei |
|---|---|
| Kopfzeile, Schnelleingabe und Liste (Desktop) | [life-areas-desktop.svg](life-areas-desktop.svg) |
| Kopfzeile und Liste (Smartphone) | [life-areas-mobile.svg](life-areas-mobile.svg) |

![Lebensbereiche, Desktop](life-areas-desktop.svg)

- **Werte:** „Privat“ (`PERSONAL`, Icon Haus) und „Beruflich“ (`WORK`, Icon Aktentasche); weitere Bereiche nur per
  Code-Änderung in allen Services.
- **Globaler Umschalter** in der Kopfzeile: „Alle Bereiche“ (Standard) / „Privat“ / „Beruflich“. Er gilt für alle
  Listen (Aufgaben, Notizen, Warnungen, Termine inkl. Monat, Letzte Eingaben); eine gerade sichtbare Liste lädt sofort
  neu. Die Wahl wird im `localStorage` gemerkt (`andy.lifeArea.filter`). Auf dem Smartphone nur Icons, der Name steht
  im Tooltip und `aria-label`.
- **Schnelleingabe:** Neue Eingaben gehören zum gewählten Bereich (Hinweis statt Auswahl). Bei „Alle Bereiche“
  erscheinen Chips „Privat“ / „Beruflich“; vorausgewählt ist der zuletzt gewählte Bereich (`andy.lifeArea.input`,
  beim ersten Mal „Privat“).
- **Anzeige:** In Listen ein kleines Icon mit Tooltip, auf Detailseiten in der Karte „Herkunft“ „Bereich: …“.
- **Unveränderlich:** Der Bereich wird bei der Eingabe festgelegt (bzw. am E-Mail-Konto) und lässt sich an Elementen
  nicht ändern; die Formulare haben kein Feld dafür.
- **Bereiche je Gerät ausblenden:** Im Benutzermenü „Bereiche auf diesem Gerät“ mit Häkchen je Bereich; nur im Browser
  gespeichert (`andy.lifeArea.hidden`), kein Zugriffsschutz. Ausgeblendete Bereiche erscheinen nirgends (Umschalter,
  Listen, Letzte Eingaben, Monat, Schnelleingabe); mindestens einer bleibt sichtbar. Ist nur ein Bereich sichtbar,
  entfällt der Umschalter, und alles gehört zu diesem Bereich. Die Listen fragen dann die sichtbaren Bereiche ab
  (`?area=A&area=B`).
- **Technik:** `LifeAreaStore` (MobX) hält Filter, ausgeblendete Bereiche und den Bereich neuer Eingaben; die Listen-Stores hängen `area` an ihre
  Anfragen und laden per `reaction` neu, solange sie verbunden (sichtbar) sind.

## Projekte (Schritt 11)

Wireframes zum Plan in [AGENTS.md](../../AGENTS.md) (Schritt 11), umgesetzt wie gezeigt. Die Kopfzeile zeigt bereits den
Umschalter der Lebensbereiche.

| Ansicht | Datei |
|---|---|
| Projekte, Liste (Desktop / Smartphone) | [projects-desktop.svg](projects-desktop.svg), [projects-mobile.svg](projects-mobile.svg) |
| Projekte, Vorschläge von Andy bestätigen oder ablehnen | [projects-suggestions-desktop.svg](projects-suggestions-desktop.svg) |
| Projekt manuell anlegen (Desktop / Smartphone) | [project-new-desktop.svg](project-new-desktop.svg), [project-new-mobile.svg](project-new-mobile.svg) |
| Projekt, Details und Bearbeiten | [project-detail-desktop.svg](project-detail-desktop.svg) |
| Projekt, Vorschlag von Andy (Details) | [project-suggestion-detail-desktop.svg](project-suggestion-detail-desktop.svg) |
| Schnelleingabe mit Projekt (Desktop / Smartphone) | [quick-input-project-desktop.svg](quick-input-project-desktop.svg), [quick-input-project-mobile.svg](quick-input-project-mobile.svg) |
| Aufgaben, Projektfilter und Projektmarke | [tasks-projects-desktop.svg](tasks-projects-desktop.svg) |
| Aufgabe, Projekt in den Details | [task-detail-project-desktop.svg](task-detail-project-desktop.svg) |

![Projekte, Liste](projects-desktop.svg)

- **Navigation:** neuer Eintrag „Projekte“ (Route `/projects`, Details `/projects/:id`, Anlegen `/projects/new`) an
  erster Stelle unter „Bereiche“, da Projekte alle Elemente übergreifen (_Vorschlag_).
- **Liste:** Umschalter Aktiv (Standard) / Vorgeschlagen (mit Anzahl) / Archiviert / Alle. Je Projekt Name,
  Beschreibung und Bereichs-Icon. Gibt es Vorschläge, weist ein Hinweis über der Liste darauf hin. „Neues Projekt“
  öffnet das Formular der Details. Die Liste folgt dem Umschalter der Lebensbereiche.
- **Manuell anlegen:** „Neues Projekt“ in der Liste (Route `/projects/new`) öffnet ein Formular mit Name (Pflicht),
  Beschreibung (optional) und Lebensbereich (Chips „Privat“ / „Beruflich“, vorbelegt mit dem angezeigten Bereich, bei
  „Alle Bereiche“ mit dem zuletzt gewählten; ein ausgeblendeter Bereich fehlt). „Anlegen“ erzeugt das Projekt sofort im
  Status **Aktiv** und führt zu seinen Details; ein doppelter Name im Bereich wird mit einem Hinweis am Feld abgelehnt.
  Der Bereich lässt sich danach nicht mehr ändern.
- **Vorschläge:** Zeile mit Marke „Vorschlag“, Bereich, Alter und den Knöpfen „Bestätigen“ (→ Aktiv) und „Ablehnen“
  (→ Abgelehnt, die Zuordnungen entfallen); der Name führt zu den Details, wo sich ein Vorschlag vor dem Bestätigen
  umbenennen lässt.
- **Details:** Name (Pflicht), Beschreibung, Bereich (nur Anzeige, nicht änderbar; angelegt wird er im Formular „Neues Projekt“), Speichern mit `version`
  (Konflikt-Hinweis wie bei den Elementen), „Archivieren“ bzw. bei Archivierten „Wieder aktivieren“. Darunter
  „Elemente des Projekts“ in vier Gruppen (Aufgaben, Termine, Notizen, Warnungen), je mit Anzahl und Links zu den
  Details; das Frontend lädt sie mit `?project=` aus den vier Element-Services.
- **Schnelleingabe:** unter dem Lebensbereich ein optionales Feld „Projekt“ mit „Kein Projekt“ (Standard) und den
  **aktiven** Projekten des gewählten Bereichs; ein Wechsel des Bereichs setzt die Auswahl zurück. Ohne Auswahl
  ordnet Andy zu oder schlägt ein Projekt vor.
- **Listen der Elemente:** neben dem Status-Umschalter ein Filter „Projekt“ (Standard „Alle Projekte“, nur Projekte der
  angezeigten Bereiche) und eine Marke mit dem Projektnamen je Element (bei Notizen, Warnungen und Terminen ebenso).
- **Details der Elemente:** Feld „Projekt (optional)“ mit den aktiven Projekten des Bereichs des Elements, Hinweis, dass
  eine Änderung als Bearbeitung zählt; in der Karte „Herkunft“ steht „Projekt: …“. Bei Warnungen entfällt das
  Formular, das Projekt lässt sich dort über eine eigene Auswahl setzen.
- **Tags:** In den Listen stehen die Tags je Element als kleine Marken. Neben dem Projektfilter gibt es einen Filter „Tag“
  (Standard „Alle Tags“) mit den Tags der angezeigten Bereiche (`GET /<elemente>/tags?area=`); im Kalender (Liste) blendet
  ein gewählter Tag die fälligen Aufgaben aus, die Monatsansicht hat keinen Tag-Filter. In den Details steht das Feld
  „Tags“: vorhandene Tags als Chips mit „×“, ein Eingabefeld (Enter, Komma oder Verlassen des Feldes fügt hinzu) mit
  Vorschlägen der Tags des Bereichs. Tags werden wie im Backend normalisiert (klein, einfache Leerzeichen, ohne „#“,
  höchstens 30 Zeichen, höchstens 20 je Element). Bei Aufgaben, Notizen und Terminen gehen sie mit „Speichern“ im
  `PUT` mit und zählen als Bearbeitung; bei Warnungen wird sofort `PUT /alerts/{id}/tags` aufgerufen. Ein Klick auf ein Tag
  filtert nicht (die Marken liegen im Link zur Detailseite).
- **Smartphone:** Liste und Schnelleingabe wie gezeigt; die Details folgen dem Muster der anderen Detailseiten
  (eine Spalte, Elemente untereinander).

## Kafka-Quellen

- **Route:** `/kafka` (Navigation „Kafka-Quellen“, letzter Punkt). Kein eigenes Wireframe: die Seite nutzt die Liste der
  Projekte (Box mit Einträgen).
- **Liste:** je eingerichtetem Cluster (aus `andy-kafka`) Name, Server, Topic-Muster, Bereichs-Symbol, Zustand
  („In Ordnung“ / „Fehler“ mit Anzahl und letzter Fehlermeldung, nur wenn eingeschaltet) und „Zuletzt gelesen“. Die
  Zugangsdaten gibt es im Frontend nicht. Der Bereichsfilter und ausgeblendete Bereiche gelten auch hier.
- **Schalter** je Cluster („An“/„Aus“, `role="switch"`): `PUT /clusters/{name}/enabled`; abgeschaltete Cluster sind
  ausgegraut. Nach dem Einschalten geht es dort weiter, wo der Cluster aufgehört hat.
- **Aktualisierung:** `andy-kafka` hat keinen Push; die Seite lädt beim Öffnen, alle 10 Sekunden und über den Button
  „Aktualisieren“ neu.
- **Herkunft von Warnungen aus Kafka:** „Aus einem Kafka-Topic angelegt“ mit Cluster und Topic.

## Benachrichtigungen (Warnungen, neue Aufgaben, Termine)

- **Wirkung:** Der **Browser** zeigt Benachrichtigungen des Betriebssystems; ein Klick darauf holt Andy in den Vordergrund und
  öffnet das Element:
  - **Neue Warnung:** Titel der Warnung, Text „System · Meldung“, gekürzt auf 120 Zeichen.
  - **Neue Aufgabe:** „Neue Aufgabe: <Titel>“, Text „fällig <Datum> · <Beschreibung>“ (nur was es gibt, gekürzt auf 120 Zeichen).
  - **Termin:** „In <n> Min.: <Titel>“ (n höchstens 5), Text „Uhrzeit · Ort“.
- **Schalter:** ein gemeinsamer im Benutzermenü, **je Gerät** („Benachrichtigungen (Warnungen, Termine, neue Aufgaben)“, im
  `localStorage`). Der Browser verlangt die Freigabe als Reaktion auf einen Klick; der Schalter fragt sie an. Ohne Freigabe,
  bei Ablehnung (Hinweis: in den Einstellungen der Website ändern) oder in einem Browser ohne Benachrichtigungen ist er
  gesperrt.
- **Welche:** immer nur in einem **auf diesem Gerät sichtbaren** Lebensbereich und auch, wenn Andy im Vordergrund ist.
  - Warnungen und Aufgaben: nur **neue** (nie geänderte, auch nicht nach Bestätigen, Erledigen oder Aktualisieren durch
    `andy-core`), die offen sind. Je Element höchstens eine Meldung (`tag` = ID).
  - Termine: nur Termine **mit Uhrzeit** (keine ganztägigen, keine abgesagten), **5 Minuten vor dem Beginn**; öffnest du Andy
    später (aber vor dem Beginn), kommt die Meldung dann. Je Termin und Beginn einmal (bis zum Neuladen der Seite; ein
    verschobener Termin meldet sich für den neuen Beginn).
- **Technik:** `NotificationSettingsStore` hält den Schalter. `AlertNotificationStore` und `TaskNotificationStore` lauschen auf
  jeder Seite auf das Push-Signal von `andy-alert` bzw. `andy-task` (`/topic/alerts`, `/topic/tasks`), laden das Element und
  entscheiden; `TaskNotificationStore` verbindet sich nur, solange der Schalter an ist. `AppointmentReminderStore` lädt bei
  eingeschaltetem Schalter die Termine der nächsten 24 Stunden (`GET /appointments/range`; Push-Signal und alle 5 Minuten
  aktualisiert) und prüft sie alle 30 Sekunden. Die Benachrichtigung selbst steckt hinter `Notifier`
  (`services/notifier.ts`).
- **Grenze:** Es sind Benachrichtigungen des Browsers, solange Andy in einem Tab oder Fenster geöffnet ist (ein schlafender
  Tab im Hintergrund kann Prüfungen verzögern). Eine Meldung bei geschlossenem Browser bräuchte Web Push (Service Worker,
  Push-Dienst, Schlüssel auf dem Server) und ist nicht umgesetzt.

## Graph (Schritt 17)

- **Navigation:** neuer Eintrag „Graph“ (Route `/graph`, Symbol `Network`). Die Seite lädt `GET /graph` von `andy-graph`
  (`GraphStore`) und zeigt den Graphen mit **Cytoscape.js** (Canvas): Zoomen und Ziehen mit der Maus bzw. dem Finger.
- **Knoten:** Aufgaben, Notizen, Termine und Warnungen als Kreise (Farbe nach Art), Projekte als abgerundete Quadrate, **Tags** als
  Rauten und **Tage** als Etiketten; nicht mehr aktuelle Knoten sind blasser. Eine Legende steht unter dem Graphen. Kanten:
  Element → Projekt, → Tag, → Tag des Datums.
- **Steuerung:** Arten (Schalter, Standard alle sieben), Projekt, Tag (alle Tags der gezeigten Bereiche aus den vier
  Element-Services), Zeitraum **Von/Bis** (Elemente ohne Datum bleiben erhalten), „Auch erledigte, archivierte und
  vergangene“ (Standard aus), **Knotenzahl** (100–100.000, Standard 1000; Eingabe wird beim Verlassen des Feldes oder mit Enter
  übernommen und in den erlaubten Bereich gebracht) und „Aktualisieren“ (keine Live-Aktualisierung). Der globale
  Lebensbereichsfilter gilt ebenfalls.
- **Hinweise:** „gekürzt“ (`truncated`: es werden die zuletzt geänderten Elemente gezeigt, bis das Limit erreicht ist) und bei
  mehr als 5.000 Knoten, dass nur ein einfaches Raster-Layout benutzt wird (eine Kräfteberechnung würde im Browser zu lange
  dauern).
- **Auswahl:** Ein Klick auf einen Knoten zeigt darunter Titel, Art, Bereich und Status mit „Details öffnen“ (Aufgabe, Notiz,
  Termin, Warnung, Projekt) bzw. „Nach diesem filtern“ (Tag: Tagfilter, Tag: Zeitraum dieses Tages, Projekt: Projektfilter).
  Ein Klick auf den Hintergrund hebt die Auswahl auf.
- **Technik:** `GraphCanvas` kapselt Cytoscape (in den Tests durch eine Attrappe ersetzt, weil jsdom kein Canvas hat);
  `graphElements.ts` wandelt die Antwort in Elemente um und wählt das Layout.

## Offen (_TODO_)

- Monitoring als ein Eintrag oder später mit Unterpunkten (Heimnetz & Server, Smart Home & Energie,
  Gesundheit & Gewohnheiten, Andy selbst).
