# Mandantenfähigkeit (Andy als Service für Dritte)

> **Hinweis:** Die in diesem Dokument genannten Services der Version 0 (`andy-core`, `andy-task`, `andy-platform` usw.) sind entfernt; ihre Aufgaben übernimmt der Service `andy` ([andy/README.md](andy/README.md)). Namen und Pfade hier sind historisch.

> **Entwurf, nicht abgeschlossen.** Diese Datei hält Ideen und Entscheidungen fest, damit sie nicht verloren gehen.
> Sie wird **nur bei Fragen zu Mandantenfähigkeit, Multitenancy oder Andy als Angebot für Dritte** gelesen; im Alltag gilt
> weiter der Grundsatz aus [AGENTS.md](AGENTS.md): Andy ist für **einen einzelnen Benutzer** gebaut. Nichts hiervon ist ohne
> ausdrücklichen Auftrag umzusetzen.

## Ausgangslage

Andy kennt keinen Benutzer und keinen Mandanten: Tabellen, Kafka-Topics, Push-Kanäle (`/topic/...` sind Broadcasts) und
Konfiguration (Docker-Secrets für KI-Anbieter, E-Mail-Konten, Kafka-Quellen) sind global.

## Entscheidungen

| Thema | Entscheidung |
|---|---|
| **Datentrennung** | **Eigenes Postgres-Schema je Mandant und Service** (z. B. `andy_task_<tenant>`). Kein gemeinsames Schema mit `tenant_id`. |
| **KI-Schnittstellen** | Konfiguriert der **Benutzer selbst** (Anbieter, Modell, Basis-URL, Schlüssel), nicht der Betreiber über Secrets. |
| **Mandant** | **Erst Person, später Organisation:** zunächst ein Benutzer je Mandant, aber im Datenmodell sind **Benutzer und Mandant getrennt** (ein Mandant kann später mehrere Benutzer haben). |
| **Anmeldung** | **Ein eigener Keycloak-Realm je Mandant.** Der Realm (Issuer des Tokens) bestimmt den Mandanten. |
| **Mandant anlegen** | **Zuerst nur der Betreiber bzw. per Einladung**, keine öffentliche Registrierung (Selbstbedienung kann später folgen). |
| **Ablauf** | Neuer Service **`andy-tenant`** (Mandantenverwaltung): führt das Register (ID, Realm, Status), legt den Realm per Keycloak-Admin-API an und veröffentlicht ein Event (z. B. `andy_tenant_tenant`); jeder Service legt daraufhin das Schema des Mandanten an und migriert es (Muster wie die Projekt-Kopie). |
| **Löschen** | **Sperren, Frist, dann endgültig:** erst gesperrt (Anmeldung aus, Daten bleiben, z. B. 30 Tage Frist), danach endgültig (Schemas aller Services, Realm, Konfiguration, Schlüssel); die Löschung wird protokolliert. |
| **Kafka-Daten beim Löschen** | **Kurze Aufbewahrung der Topics** (z. B. 7 Tage): Reste gemeinsamer Topics verschwinden von selbst. |
| **E-Mail-Konten** | **IMAP (App-Passwort) und OAuth (Gmail/Microsoft)**; Zugangsdaten und Tokens verschlüsselt in der Datenbank des Mandanten (`andy-mail`). |
| **Kafka-Quellen** | **Nur für den Betreiber-Mandanten** (`andy-kafka`); Dritte tragen keine beliebigen Server ein (SSRF, Netzscans). |
| **Outlook-Plugin** | **Upload per HTTPS** an `andy-mail` mit einem **persönlichen, widerrufbaren Token** (nicht mit der Outlook-Anmeldung). |
| **Schlüssel** | **Hauptschlüssel als Docker-Secret, je Mandant ein eigener Datenschlüssel** (Envelope-Verschlüsselung); die Löschung des Mandanten vernichtet auch dessen Schlüssel. |
| **Hintergrundjobs** | **Arbeit über Kafka verteilen:** Jobs sind Nachrichten (Mailabruf je Konto, Analyse je Eingabe), mehrere Instanzen eines Services teilen sich die Last. |
| **Fairness der KI-Analyse** | **Reihum je Mandant (Round-Robin)** und **Begrenzung gleichzeitiger KI-Aufrufe je Mandant**. |
| **Mailabruf** | **Jede Minute je Konto, Starts versetzt** (Jitter), mit Verbindungsobergrenze und Zeitlimit. |
| **Dauerhafte Fehler** | **Pausieren, Wartezeit steigern, Benutzer informieren**; andere Mandanten bleiben unberührt. |
| **Plattform** | **Docker Swarm wie heute, Hosting in der EU**; Kubernetes erst, wenn es skalieren muss. |
| **Abrechnung** | **Zuerst manuell (Rechnung), keine Zahlungsanbindung**; die Nutzung wird schon gezählt, um später Tarife und Limits zu ermöglichen. |
| **Sicherung** | **Ganze Datenbank sichern, Wiederherstellung je Mandant aus der Sicherung** (Schemas einzeln zurückspielen). |
| **Support-Zugriff** | **Kein Standardzugriff** des Betreibers auf Inhalte; nur mit **zeitlich begrenzter Freigabe des Mandanten** und **protokolliert** (Audit-Log); Logs ohne Inhalte. |
| **Reihenfolge** | **Fundament für alle Services auf einmal**, danach Mandantenverwaltung, Konfiguration, Jobs und Betrieb (siehe „Reihenfolge der Umsetzung“). |
| **Gemeinsamer Code** | **Gemeinsame Bibliothek** (Maven-Modul `andy-tenancy`, Spring-Boot-Starter) statt Kopien je Service. |
| **Mindestumfang vor dem ersten externen Mandanten** | Datentrennung, Realm, Löschen/Export; KI-Konfiguration und IMAP-Konten in der Oberfläche; faire Jobs, Backups, Zähler, rechtliche Dokumente. **Später:** OAuth und Outlook-Upload. |
| **Einführung** | **Kein Pilot mit eigenen Instanzen:** gleich mandantenfähig bauen. |

## Folgen der Entscheidungen (zu klären und zu planen)

- **Schema je Mandant und Service:**
  - Die Services wählen das Schema pro Anfrage bzw. pro Event (Mandant aus dem JWT bzw. aus dem Event). Das braucht eine
    Verbindung, die das Schema umschaltet (Routing-DataSource oder `search_path`), und einen zentralen `TenantContext`.
  - **Flyway** muss beim Anlegen eines Mandanten alle Schemas des Mandanten migrieren und bei jedem Update alle
    vorhandenen Mandanten (Dauer, Fehlerbehandlung, Reihenfolge).
  - Stärkere Isolation und einfaches Löschen/Exportieren/Sichern je Mandant; dafür mehr Schemas (Mandanten × Services) und
    Verbindungen. Obergrenze der Mandantenzahl pro Datenbank ist zu klären.
  - Der Mandant muss in **jedem Kafka-Event** stehen (Header oder Feld) und beim Konsumieren den `TenantContext` setzen;
    Kafka-Topics bleiben gemeinsam (kein Topic je Mandant). Gleiches gilt für Push-Kanäle (je Mandant/Benutzer statt Broadcast)
    und für `andy-graph` (Knoten und Hubs je Mandant).
  - Der Dienst-Benutzer von Kafka und Postgres bleibt je Service; die Trennung im Schema schützt nicht vor einem Fehler im
    Code, daher Tests, dass kein Mandant Daten eines anderen sieht (auch Tag-Vorschläge, Graph, Push).
- **KI-Konfiguration durch den Benutzer:**
  - Die Schlüssel liegen **verschlüsselt in der Datenbank** des Mandanten (nicht in Docker-Secrets); Schlüsselverwaltung
    (Hauptschlüssel, Rotation) ist zu klären. Schlüssel werden nie im Klartext angezeigt oder geloggt.
  - Die bisherige Zuordnung KI-Anbieter je **Lebensbereich** (Privat/Beruflich) bleibt sinnvoll und gilt je Mandant.
  - Ohne eigene Konfiguration kann ein Mandant keine KI nutzen (Hinweis im Frontend); Verbrauch und Fehler des
    Anbieters des Benutzers gehen zu seinen Lasten. Eine Oberfläche zum Einrichten und Prüfen (Verbindungstest) fehlt noch.
  - Bei fremden Anbietern gehen E-Mail- und Notizinhalte dorthin: der Benutzer verantwortet die Verträge mit seinem
    Anbieter; Hinweis in den Nutzungsbedingungen.

- **Mandanten anlegen und löschen (`andy-tenant`):**
  - Zustände eines Mandanten: z. B. `PROVISIONING`, `ACTIVE`, `SUSPENDED`, `DELETING`, `DELETED`. Anlegen und Löschen sind
    mehrstufig und müssen **wiederholbar und fehlertolerant** sein (halb angelegter Mandant, Service gerade nicht erreichbar):
    der Mandant gilt erst als `ACTIVE`, wenn alle Services das Schema melden; bei der Löschung ebenso rückwärts.
  - Jeder Service reagiert auf die Mandanten-Events (anlegen, sperren, löschen), startet bzw. beendet dessen Hintergrundjobs
    (Mailabruf, Kafka-Reader) und löscht beim endgültigen Löschen sein Schema. Neue Services müssen bestehende Mandanten
    beim Start nachziehen (Register lesen).
  - Das Anlegen setzt auch den ersten Benutzer des Realms (Einladung per E-Mail) und die Vorlage des Realms.
  - **Löschung und Kafka:** Mit kurzer Aufbewahrung bleiben Inhalte gelöschter Mandanten höchstens so lange in den Topics (auch
    Retry- und DLT-Topics), wie die Aufbewahrung dauert; das gehört in die Datenschutzerklärung. **Folge:** Ein Consumer, der neu
    startet (z. B. `andy-graph`) oder ein neues Schema für einen Mandanten bekommt, kann seinen Bestand **nicht mehr aus den
    Topics** aufbauen. Dafür braucht es je Service einen **Neuaufbau aus der eigenen Datenbank** (Events erneut senden, z. B. per
    Admin-Endpunkt) oder der Service liest die Daten der Quelle (Datenbank der Produzenten) neu ein. Die Annahme
    „Graph baut sich aus der Topic-Historie auf" gilt dann nicht mehr.
  - **Export** vor der Löschung (Datenübertragbarkeit): je Service ein Export der Mandantendaten, gebündelt von `andy-tenant`
    (Format und Umfang offen).

- **Konfiguration je Mandant im Überblick** (liegt jeweils im Schema des Mandanten beim zuständigen Service, Einstellungen im
  Frontend; bisher Docker-Secrets oder Umgebungsvariablen):

  | Konfiguration | Service | Bisher | Künftig |
  |---|---|---|---|
  | KI-Anbieter je Lebensbereich (Anbieter, Modell, URL, Schlüssel) | `andy-core` | Secrets/Umgebung | Benutzer, verschlüsselt, Verbindungstest |
  | E-Mail-Konten (IMAP, OAuth) mit Lebensbereich | `andy-mail` | Secret `mail_accounts_v<n>` | Benutzer, verschlüsselt |
  | Outlook-Upload (Token) | `andy-mail` | lokales Verzeichnis | Token des Benutzers, widerrufbar |
  | Kafka-Quellen | `andy-kafka` | Secret `kafka_sources_v<n>` | nur Betreiber-Mandant |
  | Zeitzone (Tage im Graphen, Fälligkeiten) | `andy-graph` u. a. | `app.graph.time-zone` | je Mandant |
  | Sprache, Benachrichtigungen, Ansicht | Frontend | `localStorage` je Gerät | bleibt je Gerät |

- **E-Mail mit OAuth:**
  - Je Anbieter eine registrierte OAuth-App (Gmail, Microsoft; bei Gmail Prüfung für sensible Bereiche), Einwilligung
    des Benutzers, Weiterleitung (Callback) über `andy-mail` oder das Frontend; Access- und Refresh-Token verschlüsselt, mit
    Erneuerung und Widerruf (z. B. bei Löschung des Mandanten). Der Abruf läuft je Konto mit dem gültigen Token statt Passwort.
  - Das ersetzt für Microsoft 365 den Weg über das Outlook-Plugin nicht zwingend; beide Wege bleiben möglich.
- **Outlook-Plugin mit Upload:** Das Plugin ruft dann das Netz auf (bisher nie) und braucht Einstellungen für Adresse und Token
  sowie die Berechtigung für diese Adresse; die Zusage „liest nur die Anzeige, ruft kein Netz auf“ ist anzupassen
  (Datenschutzhinweis). Der Endpunkt prüft das Token, ordnet den Mandanten zu und begrenzt Größe und Häufigkeit.
- **Schlüsselverwaltung:** Der Hauptschlüssel liegt als Docker-Secret; Datenschlüssel je Mandant (verpackt mit dem
  Hauptschlüssel) in der Datenbank. Rotation des Hauptschlüssels (neu verpacken), Sicherung des Hauptschlüssels (ohne ihn sind alle
  Zugangsdaten verloren) und ein späterer Wechsel zu KMS/Vault sind zu planen.

- **Jobs über Kafka (Planer und Arbeiter):**
  - Ein **Planer** je Service erzeugt die Jobs (z. B. „Konto X abrufen“ mit versetztem Start, „Eingabe Y analysieren“) und
    veröffentlicht sie auf Job-Topics; **Arbeiter** (beliebig viele Instanzen) konsumieren sie. Die Job-Topics haben kurze
    Aufbewahrung wie die übrigen Topics.
  - **Spannung zu Kafka:** Kafka verteilt nach Partition, nicht fair nach Mandant; ein Mandant mit großem Rückstand würde andere
    auf derselben Partition aufhalten (Head-of-Line-Blocking). Deshalb gibt der Planer die Arbeit **dosiert** in die Job-Topics
    (Round-Robin über die Mandanten aus der Datenbank, je Mandant höchstens N Jobs gleichzeitig „in Arbeit“), statt alles sofort
    einzustellen; der Rückstand bleibt in der Datenbank des Mandanten (z. B. Eingaben mit Status „empfangen“). Der Arbeiter meldet
    das Ende, damit der Planer nachlegt.
  - **Doppelte Ausführung vermeiden:** Jobs sind idempotent (Eingaben haben die eindeutige Quelle, Mails die Nachrichten-ID);
    je Konto gibt es eine Markierung „läuft“ mit Zeitablauf, damit nicht zwei Instanzen dasselbe Konto gleichzeitig lesen.
  - Neue oder wieder aktivierte Mandanten werden aus dem Register (Event von `andy-tenant`) aufgenommen; gesperrte oder
    gelöschte nicht mehr bedient.
- **Begrenzungen der KI-Analyse:** je Mandant höchstens N gleichzeitige Aufrufe (Standard z. B. 2; passt auch zu den
  Rate-Limits der KI-Anbieter des Benutzers) und Reihum-Vergabe; die Rechenzeit der Plattform teilen sich alle, die Kosten und
  Limits des KI-Anbieters trägt der Benutzer. Weitere Begrenzungen (Länge der Warteschlange, Tageskontingent je Tarif) sind noch
  nicht entschieden, siehe offene Fragen.
- **Mailabruf:** Die Konten werden über die Minute verteilt (Jitter) abgerufen, mit Zeitlimit je Verbindung und einer
  Obergrenze gleichzeitiger IMAP-Verbindungen je Instanz.
- **Fehler je Konto bzw. Job:** Nach wiederholten Fehlern (falsches Passwort, abgelaufenes Token, ungültiger KI-Schlüssel)
  wird der Job **pausiert** mit steigender Wartezeit (z. B. 1, 2, 4 … bis höchstens eine Stunde), der Zustand ist im Frontend
  sichtbar, und der Benutzer wird informiert (z. B. als Warnung in `andy-alert`). Ein Fehler eines Mandanten darf Jobs anderer
  Mandanten nicht verzögern (eigene Zähler je Konto, kein gemeinsamer Wiederholungsstau).

- **Betrieb (Swarm, EU):**
  - Mehrere Knoten, Anpassung von `swarm/` und `setup.sh` für den Mehrmandantenbetrieb (Mandanten-Register, Realm-Vorlage,
    Hauptschlüssel als Secret, Job-Topics mit kurzer Aufbewahrung, mehrere Instanzen je Service). Öffentliche TLS-Zertifikate
    (z. B. Let's Encrypt) statt step-ca für die Adressen der Mandanten; Adressen je Mandant (Subdomain) vorbereiten, weil das
    Frontend den Realm vor der Anmeldung kennen muss.
  - Überwachung und Alarme je Mandant (Fehlerraten, Rückstände der Jobs, pausierte Konten), Status-Seite; Betrieb der
    Datenbank (Verbindungen bei vielen Schemas, Größe, Wartung).
- **Abrechnung (zuerst manuell):** Preise je Mandant fest vereinbart, Rechnung manuell. Vorbereitet werden: **Nutzungszähler** je
  Mandant (Eingaben, analysierte Mails, Speicher, Konten) und **Limits/Kontingente** (nicht erzwungen, nur gemessen), damit
  Tarife, Zahlungsanbieter und Sperre bei Zahlungsausfall später ohne Umbau folgen können (der Ablauf „sperren, Frist, löschen“
  steht schon).
- **Sicherung und Wiederherstellung:** Tägliche Sicherung des Postgres-Servers; ein einzelner Mandant wird aus der Sicherung
  durch Zurückspielen seiner Schemas (alle Services) wiederhergestellt, auch Keycloak (Realm) und der Datenschlüssel des
  Mandanten (Hauptschlüssel getrennt und sicher aufbewahren). **Gelöschte Mandanten** verschwinden aus den Sicherungen mit deren
  Aufbewahrungsfrist (z. B. 30 Tage); das steht in der Datenschutzerklärung (zusammen mit der Aufbewahrung der Kafka-Topics).
  Wiederherstellung regelmäßig testen.
- **Datenschutz und Recht** (mit Rechtsberatung zu klären, hier nur die Liste):
  - Der Betreiber ist **Auftragsverarbeiter**: Auftragsverarbeitungsvertrag (AV) mit jedem Mandanten, Datenschutzerklärung,
    Verzeichnis der Verarbeitungstätigkeiten, technische und organisatorische Maßnahmen (Isolation der Schemas, Verschlüsselung der
    Zugangsdaten, Zugriffsprotokoll), Löschkonzept (Sperre, Frist, Topics, Sicherungen), Auskunft und Export.
  - **KI-Anbieter:** Der Benutzer wählt und bezahlt sie selbst und verantwortet die Verträge; Hinweis in den Nutzungsbedingungen,
    dass Inhalte dorthin gehen (die Plattform leitet nur weiter, speichert keine Antworten außer den angelegten Elementen).
  - **Unterauftragsverarbeiter** des Betreibers (Hosting, Backup, E-Mail-Versand für Einladungen) benennen. Impressum,
    Nutzungsbedingungen, Verfügbarkeit (SLA) und Haftung klären.
  - **Support-Zugriff:** Freigabe durch den Mandanten (zeitlich begrenzt, Grund), Audit-Log mit Wer/Wann/Was, Logs und
    Fehlermeldungen **ohne Inhalte** (keine Titel, Mailtexte, Schlüssel; nur IDs und Mandant).

## Reihenfolge der Umsetzung

> **Voraussetzung:** [LOCAL.md](LOCAL.md) kommt **zuerst** (Entscheidung: lokal zuerst, Mandantenfähigkeit danach). Die dort gebauten
> Schnittstellen (Ereignisbus, Authentifizierung, Konfiguration der KI und der Konten) und gemeinsamen Module werden hier mit dem
> Mandantenkontext erweitert; Stufe 1 unten baut darauf auf statt neu umzubauen.

Jede Stufe wird mit dem Benutzer geplant und freigegeben; nichts davon ist ohne Auftrag umzusetzen.

1. **Fundament in allen Services (auf einmal):**
   - Neues Maven-Modul **`andy-tenancy`** (Spring-Boot-Starter): `TenantContext`, Routing-DataSource bzw. `search_path` je
     Mandant, Prüfung von Tokens **mehrerer Issuer** (Realm = Mandant), Mandant als Header oder Feld in jedem Kafka-Event
     (Producer setzt, Consumer stellt den Kontext her), Flyway je Mandantenschema, Test-Hilfen (zwei Mandanten, Isolationstests) und
     ArchUnit-Regeln (keine Abfrage ohne Mandant).
   - Alle Services nutzen es: Schema je Mandant und Service, Mandant in den Events, Push-Kanäle je Mandant,
     `andy-graph` (Knoten je Mandant). Das Modul wird vor den Services gebaut (`build.sh`, Reihenfolge) und ersetzt die Regel
     „jeder Service ist eigenständig“ für diesen Teil (Doku in AGENTS.md anpassen).
   - **Bestand:** Das bisherige Schema wird der erste Mandant („Betreiber“); Migration der vorhandenen Daten und der Konfiguration.
   - **Risiko:** großer Umbau ohne lauffähigen Zwischenstand für Dritte. Gegenmaßnahmen: Modul zuerst mit eigenen Tests, ein
     Mandant („Betreiber“) läuft die ganze Zeit weiter, Umbau Service für Service in kleinen PRs auf einem gemeinsamen Branch,
     erst gemeinsam freigegeben.
2. **Mandantenverwaltung:** `andy-tenant` (Register, Zustände, Realm-Vorlage und Anlegen per Keycloak-Admin-API, Mandanten-Events
   mit Nachziehen neuer Services), Frontend-Anmeldung am Mandanten-Realm (Adresse je Mandant), Sperren, Löschen und Export.
3. **Konfiguration durch den Benutzer:** Schlüsselverwaltung (Hauptschlüssel, Datenschlüssel je Mandant), KI-Konfiguration mit
   Verbindungstest, IMAP-Konten in der Oberfläche, Hinweis „ohne KI-Konfiguration keine Analyse“, Onboarding.
4. **Jobs:** Planer und Arbeiter über Kafka mit Round-Robin und Begrenzungen, Pausieren bei Fehlern, Neuaufbau der Services aus der
   Datenbank (wegen kurzer Aufbewahrung der Topics), kurze Aufbewahrung einführen.
5. **Betrieb und Recht:** Backups mit getesteter Wiederherstellung je Mandant, Nutzungszähler, Überwachung und Status-Seite,
   öffentliche TLS-Zertifikate und Adressen je Mandant, mehrere Knoten, AV-Vertrag, Datenschutzerklärung, Nutzungsbedingungen.
6. **Erster externer Mandant.** Danach: OAuth (Gmail/Microsoft), Outlook-Upload mit Token, Tarife und Zahlungsanbieter,
   Kubernetes, Organisationen mit mehreren Benutzern.

## Offene Fragen

- **Anmeldung über einen Realm je Mandant:**
  - Die Services müssen Tokens **mehrerer Issuer** prüfen (Issuer-Auflösung über die Liste der Mandanten, JWKS je Realm
    zwischengespeichert). Der Mandant ergibt sich aus dem Issuer (Realm-Name); ein eigener Claim ist nicht nötig. Der
    Realm-Name sollte zugleich die Mandanten-ID für Schema-Namen und Events sein (Zeichen und Länge dafür festlegen).
  - Das Frontend muss vor der Anmeldung wissen, **welcher Realm** gemeint ist (Eingabe des Mandanten, eigene Adresse/Subdomain
    je Mandant oder Einstiegsseite) und den OIDC-Client danach auf diesen Realm einstellen. Redirect-URIs, CORS und Traefik-Routen
    passen dazu.
  - Beim Anlegen eines Mandanten wird der Realm aus einer **Vorlage** erzeugt (Client `andy-frontend`, Rollen, Einstellungen,
    erster Benutzer) über die Keycloak-Admin-API; Änderungen der Vorlage müssen auf bestehende Realms übertragen werden.
  - **Grenzen:** Sehr viele Realms belasten Keycloak (Start, Speicher); die Obergrenze ist zu messen. Eine Person, die zu
    mehreren Mandanten gehört, hat dort **getrennte Konten** (kein gemeinsames Konto über Realms). Dafür sind Benutzer,
    Anmeldeeinstellungen (z. B. Single Sign-on zu einem Firmen-Identity-Provider) und Passwortregeln je Mandant frei wählbar
    und eine Organisation mit mehreren Benutzern ist einfach ein Realm mit mehreren Konten.
- **Organisationen später:** Rollen, Einladungen, geteilte Projekte und Elemente, wem etwas gehört, Benachrichtigungen je
  Benutzer (wirkt auf das Datenmodell, deshalb Benutzer und Mandant von Anfang an trennen).
- **Mandanten anlegen und löschen:** Länge der Sperrfrist (30 Tage?), Aufbewahrung der Topics (7 Tage?), Export-Format, Neuaufbau
  der Services aus der Datenbank (siehe oben), wer die Löschung auslösen darf (Mandant selbst, Betreiber, automatisch nach
  Kündigung oder Zahlungsausfall).
- **Lebensbereiche:** bleiben vorerst die beiden festen (Privat/Beruflich); eigene Bereiche je Mandant wären eine Erweiterung.
- **Zeitzone je Mandant:** Wo wird sie eingestellt, und wirkt sie auch auf Fälligkeiten und Termine?
- **OAuth:** Welche Anbieter zuerst (Gmail, Microsoft), und wer registriert die OAuth-Apps (Betreiber)?
- **Hintergrundjobs:** Werte (gleichzeitige Aufrufe je Mandant, Wartezeiten, Obergrenzen), Aufbau der Job-Topics und Planer,
  Warteschlangenlänge und Tageskontingent je Tarif, wie ein Rückstand im Frontend angezeigt wird.
- **Betrieb:** Hosting-Anbieter und Knotenzahl, Adressschema je Mandant (Subdomain), Aufbewahrung der Sicherungen,
  Überwachung je Mandant, Status-Seite.
- **Abrechnung später:** Tarife, Zahlungsanbieter, Limits und ob sie erzwungen werden.
- **Recht:** AV-Vertrag, Datenschutzerklärung, Nutzungsbedingungen, SLA und Haftung (Rechtsberatung).
- **Onboarding:** Einladung, erster Benutzer, Einrichtung der KI-Konfiguration (ohne sie keine Analyse), Hilfe/Vorlage.
- **Umsetzung:** Zuschnitt der Bibliothek `andy-tenancy` (Kontext, Routing, Issuer, Event-Header), Weg der Bestandsdaten in den
  ersten Mandanten, Namensschema für Schemas (`andy_<service>_<mandant>`) und Länge/Zeichen der Mandanten-ID, wie viele Mandanten
  eine Datenbank verträgt.
