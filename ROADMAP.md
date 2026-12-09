# Roadmap

Reihenfolge und Stand von Andy. Die Arbeitsregeln stehen in [AGENTS.md](AGENTS.md); hier steht nur, was wann beauftragt
und umgesetzt ist. **Neue offene Aufgaben kommen in das Backlog** (`backlog/`, siehe
[AGENTS.md](AGENTS.md#aufgaben-backlogmd)); die früheren offenen Punkte stehen dort als TASK-17 bis TASK-23 (Label `v0`).

**Phase: Konzeption.** Keine Fachfunktionen implementieren, solange sie nicht ausdrücklich beauftragt sind.

**Version 1:** Reihenfolge der Umsetzung festgelegt, Schritte 1–10 als TASK-24 bis TASK-33 im Backlog (Details in
[V1.md](V1.md#umsetzung)). Schritt 1 (Gerüst `andy`, TASK-24) und Schritt 2 (`andy-admin`, Mitgliedschaften, Einladungen, Audit mit Benutzer,
Löschantrag mit Frist; TASK-25) sind erledigt, der Export eines Mandanten ist offen (TASK-40); Schritt 8 (Frontend auf `andy`, E2E-Tests auf V1, TASK-31) ist erledigt (offen: E2E für Ziele und OAuth, TASK-44); Schritt 9 (lokale Ausgabe, TASK-32) ist zum Teil umgesetzt: 9a (nur `andy`), 9b (Mandanten lokal verwalten), die Hülle aus 9c (Hauptschlüssel im
Schlüsselbund), 9d (OAuth über Loopback mit PKCE) und 9e (lokale E2E); offen ist der Umschalter im Frontend zum Anlegen, Umbenennen und Löschen
(braucht die OpenAPI der lokalen Endpunkte, TASK-45); jeder weitere Schritt nur mit ausdrücklichem
Auftrag.

Version 0 (Bestand):

- **Reihenfolge / erstes Feature:** **Verarbeitung in `andy-core`** mit der manuellen Eingabe als erster Quelle,
  in kleinen, einzeln beauftragten Schritten:
  1. Kafka im Stack (`swarm/kafka.yml`) mit TLS, SASL/SCRAM und ACLs (erledigt)
  2. Eingang: REST-Endpunkt für die manuelle Eingabe; eingehendes Event speichern (erledigt)
  3. Analyse per Spring AI (Entscheidung über den Element-Typ) (erledigt)
  4. Ausgang: erzeugte Elemente qualifizieren, speichern und auf `andy_core_<typ>` publizieren; `andy-core` im Stack (erledigt)
  5. Backend: List-Endpunkt in `andy-core` für die letzten Eingaben (Status und daraus entstandene Elemente) (erledigt)
  6. Frontend: Seite für die manuelle Eingabe (visuelle Planung in [frontend/docs](frontend/docs/README.md)),
     in Teilschritten:
     - 6a Grundgerüst mit Layout, Navigation und Platzhaltern (erledigt)
     - 6b Anmeldung: Realm `andy` per Realm-Import im Stack, Client fürs Frontend, OIDC mit
       `oidc-client-ts` + `react-oidc-context` (erledigt)
     - 6c Schnelleingabe mit Liste der letzten Eingaben, aufgeteilt in:
       - 6c-1 Push-Signal in `andy-core` per STOMP/WebSocket bei Statuswechsel einer Eingabe (erledigt)
       - 6c-2 Frontend: generierter API-Wrapper, MobX-Store, Seite und STOMP-Abonnement (erledigt)
     - 6d nginx-Image und `swarm/frontend.yml` (erledigt)
     - 6e E2E-Tests mit Playwright (erledigt)
  7. **Element-Services:** je Element-Art ein eigener Service, der die Events von `andy-core` verarbeitet
     (erste Verarbeitung: Speichern, siehe [Element-Services](AGENTS.md#element-services)). Je Service ein eigener Schritt:
     - 7a `andy-task` (Vorlage für die weiteren), aufgeteilt in:
       - 7a-1 Service selbst: Consumer mit Retry/DLT, Projection, Aufgabe, Kafka-Event, Push, REST (erledigt)
       - 7a-2 Stack-Datei, Kafka-Benutzer und ACLs, Secrets, Betriebs-README, E2E-Umgebung (erledigt)
       - 7a-3 Frontend: Seiten „Aufgaben“ (Liste) und Details/Bearbeiten, fachliche E2E-Tests (erledigt;
         Planung in [frontend/docs](frontend/docs/README.md#aufgaben-schritt-7a-3))
     - 7b `andy-alert` und `andy-note` mit Stack, Frontend-Bereichen „Warnungen“ und „Notizen“ und E2E-Tests
       (erledigt; Planung in [frontend/docs](frontend/docs/README.md#warnungen-und-notizen-schritt-7b))
     - 7c `andy-appointment` mit Stack, Frontend-Bereich „Termine“ (Liste und Monat) und E2E-Tests (erledigt;
       Planung in [frontend/docs](frontend/docs/README.md#termine-schritt-7c))
  8. Weitere Quellen; `andy-core` ordnet nur ein und verteilt weiter:
     - 8a **E-Mail per IMAP** (erledigt): ein Service `andy-mail` für alle Anbieter (Adapter je Zugriffsart statt eines
       Services je Anbieter); Konten mit App-Passwort im Secret `mail_accounts_v<n>`, Host/Port je Konto (Standard
       Gmail); Abruf jede Minute, nur neue E-Mails im Posteingang (kein Nachholen); Kopf, Text und Anhangsnamen;
       `andy-core` liest `andy_mail_email`, „Letzte Eingaben“ zeigt alle Quellen (`GET /inbound-events`).
     - 8b **Outlook (Microsoft-365-Arbeitskonto)** (erledigt): IMAP mit Passwort geht nicht mehr und OAuth braucht eine
       App-Registrierung der IT. Stattdessen schreibt das Chrome-Plugin [outlook-plugin](outlook-plugin/README.md)
       („An Andy“ im geöffneten Outlook im Web, liest nur die Anzeige, nutzt nie die Anmeldung) die E-Mail als
       Textdatei in ein Verzeichnis dieses Rechners; `andy-mail` nimmt sie dort ab (Verzeichnis-Adapter, Format in
       [andy-mail/README.md](andy-mail/README.md#verzeichnis-outlook-plugin)), veröffentlicht sie wie jede E-Mail und
       löscht die Datei.
     - 8c **Automatisches Abholen im Outlook-Plugin** (erledigt): Der Schalter „Auto“ über dem Button schaltet das Abholen neuer
       Mails ein: Das Plugin beobachtet die Liste des Posteingangs (und prüft jede Minute), öffnet neue ungelesene Mails
       nacheinander, liest sie wie der Button, sendet sie und öffnet danach wieder die zuvor gewählte Mail. Es arbeitet nur
       bei geöffnetem Outlook-Tab, nur ab dem Einschalten (Bestand gilt als bekannt) und nicht, während getippt wird. Die
       Fundstellen der Liste sind wie die übrigen nicht gegen ein echtes Konto geprüft.
  9. **Zurückgestellt bis zum Schluss:** `andy-invoice` und `andy-contract` nach demselben Muster
     (Namen, Felder und Endpunkte je Service vor der Umsetzung klären).
  10. **Lebensbereiche** (siehe [Lebensbereiche](AGENTS.md#lebensbereiche)):
      - 10a Bereich an Eingabe und allen Elementen, Weitergabe über Kafka, Anzeige und globaler Filter (erledigt)
      - 10b KI-Anbieter je Bereich (`app.ai.providers` + `app.ai.areas`, im Stack `personal`/`work`) (erledigt)
      - 10c Bereiche je Gerät ausblenden (Benutzermenü, nur im Browser gespeichert, kein Zugriffsschutz) (erledigt)
      - Entfällt mit Version 1 (Lebensbereiche werden durch Mandanten ersetzt, siehe [V1.md](V1.md)): Priorisierung und
        Benachrichtigungen je Bereich, weitere Bereiche.
  11. **Projekte** (erledigt, siehe [Projekte](AGENTS.md#projekte); Entscheidungen im Gespräch festgelegt, Umsetzung als **ein PR**):
      - **Projekt:** einfacher Sammler mit Name, optionaler Beschreibung, Status (`VORGESCHLAGEN`, `AKTIV`,
        `ARCHIVIERT`, `ABGELEHNT`) und genau einem Lebensbereich; keine Unterprojekte, **nie löschen** (nur
        archivieren/ablehnen). Name nur innerhalb eines Bereichs eindeutig (ohne Beachtung der Schreibweise);
        Umbenennen nur solange nicht archiviert; archivierte Projekte lassen sich wieder aktivieren.
      - **Zuordnung:** ein Element hat höchstens ein Projekt aus **seinem eigenen Bereich**. Bestimmt wird es (1) bei
        der Schnelleingabe (optionales Feld, Vorrang), (2) durch die KI und (3) am Element; die Änderung zählt als
        Bearbeitung (`edited`; bei Warnungen eigener Endpunkt) und wird von neueren Analyse-Ergebnissen nicht
        überschrieben. Das Projekt lässt sich auch wieder entfernen.
      - **Neuer Service `andy-project` (Port 7087):** Projekte per REST (**manuell anlegen** – sofort `AKTIV`, mit Name,
        optionaler Beschreibung und Bereich –, bearbeiten, archivieren, Vorschläge bestätigen/ablehnen), veröffentlicht jede Änderung auf `andy_project_project`, liest Vorschläge von
        `andy_core_project` (Status `VORGESCHLAGEN`).
      - **andy-core:** hält eine Kopie der Projekte; die KI bekommt die aktiven und vorgeschlagenen Projekte des
        Bereichs der Eingabe (Name, Beschreibung) und wählt keins oder eins oder **schlägt ein neues vor**; Projektnamen
        gehen nur an den KI-Anbieter desselben Bereichs. Die Eingabe bekommt ein optionales `projectId`; Element-Events
        tragen es neben `area`.
      - **Element-Services:** speichern `projectId`, filtern Listen per `?project=` und halten eine kleine Kopie der
        Projekte (ID, Bereich, Status), um ein unbekanntes oder fremdes Projekt mit `400` abzulehnen; wird ein
        Vorschlag abgelehnt, entfernen sie die Zuordnung (archivierte Projekte behalten sie).
      - **Frontend:** Navigationspunkt „Projekte“ (Liste, Details, Vorschläge bestätigen/umbenennen/ablehnen),
        Formular „Neues Projekt“, Projektfeld in Schnelleingabe und Details, Filter und Projektmarke in allen Listen; Wireframes in
        [frontend/docs](frontend/docs/README.md) vor der Umsetzung, E2E-Tests.
  12. **Aufgaben mit Fälligkeit in „Termine“** (erledigt): Die Termine-Ansicht (Liste und Monat) zeigt Aufgaben mit
      Fälligkeit zusätzlich an, als Aufgabe markiert (Marke „Aufgabe“, Symbol, Link zur Aufgabe; erledigte
      durchgestrichen als „Aufgabe erledigt“). Es entstehen keine neuen Daten und kein neues Element;
      `andy-appointment` bleibt unverändert. `andy-task` bekommt dafür `GET /tasks/due` (Bereich, Projekt), das
      Frontend lädt die Aufgaben mit einem eigenen `DueTaskStore` (live über das Push-Signal von `andy-task`).
      Die Liste zeigt Aufgaben der nächsten 365 Tage (Kommend), der letzten 365 Tage inkl. überfälliger
      (Vergangen) oder beides (Alle); sie hängen nicht am Paging der Termine. Die Filter für Bereich und Projekt
      gelten auch für Aufgaben. Eine Fälligkeit um 00:00 Uhr zeigt „fällig“ statt einer Uhrzeit.
  13. **Ideen für später** (jeweils vor der Umsetzung klären und planen):
      - 13a **Wissensdatenbank** (Backlog TASK-19): alles, was im System ist, wird einer Wissensdatenbank für eine KI bereitgestellt
        (Bereichsgrenzen beachten: Daten eines Bereichs gehen nur an den KI-Anbieter desselben Bereichs).
      - 13b **Externer Kafka als Eingangskanal** (erledigt als Schritt 14).
      - 13c **Link in der Schnelleingabe** (Backlog TASK-20): besteht die Eingabe nur aus einem Link, wird die Seite gelesen und ihr Inhalt
        analysiert.
      - 13d **Tags** (erledigt als Schritt 16): alle Elemente können Tags haben; `andy-core` ermittelt sie per KI (höchstens 5), im jeweiligen
        Element-Service sind sie erweiterbar.
      - 13e **Graph** (siehe Schritt 17): ein System, das alle Daten als Graph darstellt; Beziehungen entstehen über Projekte, Daten
        (Datum) und Tags.
  14. **Kafka-Quellen** (erledigt; Entscheidungen im Gespräch festgelegt): Neuer Service **`andy-kafka`** (Port 7088) liest
      die Topics fremder Kafka-Cluster, die auf `dlt` enden, und macht aus jeder Nachricht eine **Warnung**.
      - **Cluster:** mehrere, im Secret `kafka_sources_v<n>` (`bootstrap-servers`, `area` Pflicht, `topic-pattern` optional,
        Standard `.*dlt$`, Kafka-Client-`properties` für Anmeldung/TLS); ein Cluster ist **im Frontend ein- und
        ausschaltbar** (Seite „Kafka-Quellen“, Zustand in der Datenbank von `andy-kafka`). Ein abgeschalteter Cluster
        wird nicht gelesen und macht beim Einschalten nach der letzten Bestätigung weiter.
      - **Lesen:** ein Consumer je Cluster (nur lesend, eigene Gruppe `andy-kafka`, neue Gruppe beginnt am Ende der
        Topics, neue passende Topics werden nach höchstens 30 s gefunden); Bestätigung erst nach dem Veröffentlichen.
      - **Event:** `andy_kafka_alert` (Cluster, Bereich, Topic, Partition, Offset, Schlüssel, Inhalt gekürzt, Fehler aus den
        DLT-Kopfzeilen von Spring); die ID ist aus Cluster/Topic/Partition/Offset fest, doppelte Nachrichten ergeben eine Warnung.
      - **andy-alert** liest `andy_kafka_alert` **direkt** (ohne `andy-core`, bewusste Abweichung vom Grundsatz „alles läuft
        über `andy-core`“) und legt je Nachricht eine Warnung an: Titel = Topic, Meldung = Fehler + Inhalt, betroffenes System
        = Cluster, Schwere `WARNING`, Herkunft `KAFKA` (Cluster und Topic); Quelle `KAFKA`.
  15. **Benachrichtigungen** (erledigt): Das Frontend zeigt für jede **neue** Warnung und jede **neue** Aufgabe in einem sichtbaren
      Lebensbereich sowie **5 Minuten vor dem Beginn** eines Termins mit Uhrzeit eine Benachrichtigung des Betriebssystems
      (Browser-Benachrichtigung, solange Andy geöffnet ist; auch im Vordergrund). Ein gemeinsamer Schalter im Benutzermenü je
      Gerät, die Freigabe fragt der Browser per Klick ab. Details in
      [frontend/docs](frontend/docs/README.md#benachrichtigungen-warnungen-neue-aufgaben-termine). Web Push bei geschlossenem
      Browser ist nicht umgesetzt (Backlog TASK-21).
  16. **Tags** (erledigt; Entscheidungen im Gespräch festgelegt): Aufgaben, Notizen, Termine und Warnungen haben Tags
      (siehe [Tags](AGENTS.md#tags)).
      - **Tag:** kurzer Text, kleingeschrieben, höchstens 30 Zeichen, ohne Beachtung der Schreibweise eindeutig, **je
        Lebensbereich** (die KI sieht nur die Tags ihres Bereichs; Tag-Namen gehen nur an den KI-Anbieter desselben Bereichs).
      - **KI-Tags:** `andy-core` bekommt sie im **bestehenden Analyse-Aufruf** (Feld `tags` im Ergebnis, höchstens 5,
        keine zusätzliche Wartezeit); die bekannten Tags des Bereichs (`core_tag`, die zuletzt vergebenen 50) stehen im Prompt,
        damit die KI sie wiederverwendet. `andy-core` lernt auch die eigenen Tags des Benutzers: es konsumiert die Events der vier Element-Services
        (`andy_task_task` usw.) und übernimmt deren Tags je Bereich in `core_tag`.
      - **Eigene Tags:** Der Benutzer fügt Tags hinzu und entfernt sie (Aufgaben, Notizen, Termine: `PUT` mit `tags`, zählt
        als Bearbeitung wie beim Projekt; Warnungen: `PUT /alerts/{id}/tags`, ohne `edited`). Höchstens 20 Tags je Element.
        Neuere Core-Versionen ersetzen die Tags nur bei unbearbeiteten Elementen (Warnungen: immer).
      - **Element-Services:** Tags in einer eigenen Tabelle (`<element>_tag`), `?tag=` filtert die Listen, `GET …/tags`
        liefert die benutzten Tags (Vorschläge). Die Listen werden dynamisch abgefragt (Spring Data Criteria), keine eigenen
        `@Query`; der Tag-Filter nutzt die IDs aus der Tag-Tabelle.
      - **Frontend:** Tags in Listen und Details anzeigen, am Element hinzufügen und entfernen (Eingabe mit Vorschlägen),
        in allen vier Listen nach Tag filtern (Auswahl „Tag“ neben dem Projektfilter).
      - Nicht umgesetzt: Filter per Klick auf ein Tag, Tag in der Schnelleingabe, Tags für Projekte, Tag-Filter im Kalender (Backlog TASK-22).

  17. **Graph** (Entscheidungen im Gespräch festgelegt; Idee 13e): Neuer Service **`andy-graph`** (Port 7089) und die Seite
      „Graph“ im Frontend.
      - **Service:** liest die Events von `andy-task`, `andy-note`, `andy-appointment`, `andy-alert` und `andy-project`
        (Retry je Topic `andy_graph_<topic>_retry`, DLT `andy_graph_dlt`; die neue Consumer-Gruppe liest die vorhandene
        Topic-Historie und baut den Graphen so selbst auf) und veröffentlicht nichts. Tabellen `graph_node` und `graph_edge`.
      - **Knoten:** Aufgaben, Notizen, Termine, Warnungen, Projekte (ID des Elements) sowie **Tags** und **Tage** als Hubs je
        Lebensbereich (nie bereichsübergreifend); **Kanten:** Element → Projekt, → Tag, → Tag des Datums. Datum: Aufgabe =
        Fälligkeitstag (nur wenn gesetzt), Termin = Beginntag, Notiz und Warnung = Anlagetag (Zeitzone `app.graph.time-zone`,
        Standard `Europe/Berlin`). Abgelehnte Projekte entfallen; Hubs ohne Kanten werden gelöscht.
      - **`GET /graph`:** Filter Bereich, Art, Projekt, Tag, Zeitraum (`from`/`to`; Elemente ohne Datum bleiben erhalten),
        `all=true` (sonst nur aktuelle: offene Aufgaben, aktive Notizen, kommende Termine, offene/bestätigte Warnungen, aktive
        Projekte) und `limit` (100–100.000, Standard 1000). Es werden die zuletzt geänderten Elemente samt ihrer Knoten
        genommen, bis das Limit erreicht ist (`truncated`).
      - **Frontend:** Seite „Graph“ mit Cytoscape.js (Kraftlayout bis 5.000 Knoten, darüber ein statisches Layout), Steuerung
        für Knotenzahl, Arten, Projekt, Tag, Zeitraum und „auch erledigte/archivierte“; Klick auf einen Knoten zeigt eine
        Kurzinfo mit Link zu den Details bzw. „Nach diesem filtern“. Keine Live-Aktualisierung (Button „Aktualisieren“).
      - Nicht umgesetzt: Bearbeiten im Graphen, Live-Aktualisierung, Pfad-/Nachbarschaftsabfragen (Backlog TASK-23).

  Keiner dieser Schritte ist ohne ausdrücklichen Auftrag umzusetzen.

Weitere offene Punkte stehen im Backlog: Firefox meldet „Nicht sicher“ (TASK-17), E-Mails stärker filtern (TASK-18).

Bei offenen Punkten keine Entscheidungen eigenmächtig treffen, sondern Vorschläge zur Auswahl vorlegen (siehe
[Grundprinzip 3](AGENTS.md#grundprinzipien)).
