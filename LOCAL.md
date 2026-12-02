# Lokale Ausgabe (Andy als Paket, das der Anwender startet)

> **Entwurf, nicht abgeschlossen.** Diese Datei hält Ideen und Entscheidungen fest, damit sie nicht verloren gehen.
> Sie wird **nur bei Fragen zur lokalen Ausgabe, zum Desktop-Paket oder zu Andy ohne Server** gelesen; im Alltag gilt der Betrieb
> aus [AGENTS.md](AGENTS.md) und [swarm/AGENTS.md](swarm/AGENTS.md). Nichts hiervon ist ohne ausdrücklichen Auftrag
> umzusetzen. Das Gegenstück ist [TENANCY.md](TENANCY.md) (Andy als Service für Dritte).

## Ziel

Andy als **ein Paket**, das der Anwender auf seinem Rechner installiert und startet: **ohne Docker, ohne Server, ohne
Kafka-/Datenbankkenntnisse** und **ohne lokale Chrome-Erweiterung**.

## Ausgangslage

Heute sind es ~8 Services mit eigenen Datenbank-Schemas, Kafka (SASL/SCRAM, ACLs), PostgreSQL, Keycloak, Traefik, step-ca und
ein nginx-Frontend; der Betrieb ist ein Docker-Swarm-Stack. Das Outlook-Plugin schreibt Mails in ein lokales Verzeichnis.

## Entscheidungen

| Thema | Entscheidung |
|---|---|
| **Paketform** | **Desktop-App mit eingebetteten Diensten**: ein Installer je System (Windows, macOS, Linux), eine Anwendung mit Fenster und Tray, die alles selbst startet. |
| **Architektur** | **Ein Prozess (modularer Monolith)**: die Services laufen als Module in einem Prozess, **Ereignisbus im Speicher** statt Kafka, **eingebettete Datenbank**, **kein Keycloak**. |
| **Outlook** | **Kein Plugin:** Mails per **Drag-and-drop** (`.eml`/`.msg`) in die Oberfläche, über einen **überwachten Ordner** oder durch **Weiterleiten an ein IMAP-Postfach**, das Andy liest. |
| **Datenbank** | **Eingebettetes PostgreSQL** (mitgeliefert, startet mit der App); ein Code und dieselben Migrationen für Server und lokal. |
| **Anmeldung** | **Keine Anmeldung**; die App hört nur auf `127.0.0.1`, die Oberfläche öffnet mit einem **zufälligen Token je Start** (Schutz vor Zugriffen fremder Webseiten und Programme auf localhost). |
| **Codebasis** | **Eine Codebasis, zwei Ausgaben:** die Services bleiben Module, die Serverausgabe startet sie getrennt (Kafka, Keycloak), die lokale bündelt sie in einem Prozess. |
| **Hülle** | **Electron** (Fenster, Tray, Benachrichtigungen); startet das mitgelieferte Java-Programm und das eingebettete PostgreSQL als Begleitprozesse. |
| **Systeme** | **macOS zuerst** (Apple Silicon und Intel); Windows und Linux folgen. |
| **Updates** | **Automatische Prüfung mit Bestätigung** (signierte Versionen über einen Update-Kanal, z. B. GitHub Releases); vor der Datenbank-Migration wird automatisch gesichert. |
| **Umfang der ersten Version** | **Kern mit KI-Einstellungen, E-Mail, Graph und fremde Kafka-Cluster als Quelle.** Der Import von Daten einer Serverinstallation ist **nicht** Teil der ersten Version (Wunsch offen, siehe unten). |
| **Reihenfolge** | **Von innen nach außen:** Schnittstellen, dann Monolith `andy-local`, dann Einstellungen, dann Hülle, dann Paket (siehe „Reihenfolge der Umsetzung“). |
| **Verhältnis zur Mandantenfähigkeit** | **Lokal zuerst, Mandantenfähigkeit danach** (TENANCY.md): die Abstraktionen werden hier gebaut und dort mit dem Mandantenkontext wiederverwendet. |
| **KI** | **Eigener Schlüssel oder lokales Modell** (z. B. Ollama), **im Programm einstellbar** je Lebensbereich; Schlüssel im Schlüsselbund des Betriebssystems. |

## Folgen der Entscheidungen (zu klären und zu planen)

- **Electron als Hülle (macOS zuerst):**
  - Der Hauptprozess startet **PostgreSQL** und das **Java-Programm** (`andy-local`, mit mitgelieferter `jlink`-Laufzeit), wartet
    auf deren Bereitschaft (Gesundheitsprüfung), öffnet das Fenster und beendet beide beim Schließen (auch bei Absturz). Ein Tray-Symbol
    bleibt auch ohne Fenster, **Benachrichtigungen** (Warnungen, Termine, neue Aufgaben) kommen über Electron und funktionieren auch,
    wenn das Fenster geschlossen ist (Programm bleibt im Tray).
  - **Token:** Der Hauptprozess erzeugt das Token je Start, gibt es dem Java-Programm (Umgebung oder Standardeingabe) und setzt es
    in den Anfragen der Oberfläche (und des WebSockets) selbst in den Header; die Seite sieht das Token nie. Eine **zweite
    Instanz** verhindert `requestSingleInstanceLock` (die zweite öffnet das Fenster der ersten).
  - **Größe:** Electron (~150 MB) + Java-Laufzeit + PostgreSQL + Jars; je Architektur ein Build (Apple Silicon `arm64`, Intel `x64`)
    oder ein „universal“-Paket (größer). Zielgröße und Startzeit sind zu messen.
  - **macOS:** Signierung mit Apple-Entwicklerzertifikat und **Notarisierung** (Pflicht, sonst blockiert Gatekeeper), Entitlements für
    Begleitprozesse; Schlüssel der KI im **Schlüsselbund** (Electron `safeStorage`), Verteilung als `.dmg`/`.zip`.
  - **Dateiablage:** Daten und Eingangsordner liegen im Benutzerverzeichnis (`~/Library/Application Support/Andy`), der
    überwachte Eingangsordner ist wählbar; macOS fragt beim ersten Zugriff auf Ordner um Erlaubnis.
- **Updates (automatisch mit Bestätigung):** Die App prüft beim Start und regelmäßig auf neue Versionen (`electron-updater` mit
  signierten Veröffentlichungen), zeigt „Neue Version, jetzt aktualisieren?“, beendet Java und PostgreSQL, **sichert die Datenbank
  (Dump) vor der Migration**, installiert und startet neu. Flyway migriert beim Start; schlägt es fehl, bleibt die Sicherung
  und die alte Version ist wiederherstellbar. Ein Update-Kanal und Signierschlüssel sind zu verwalten.
- **Ereignisbus im Prozess (umgesetzt in `andy-platform`, Stufe 1c):** dauerhaftes Log in der Datenbank, Handler je
  `@EventHandler`, Wiederholung und Dead Letters, ein neuer Handler liest die ganze Historie; Details und Grenzen
  (Ereignis geht verloren, wenn der Prozess zwischen Commit und Schreiben abstürzt; Log wird nicht aufgeräumt) stehen in
  [andy-platform/README.md](andy-platform/README.md). Die Kafka-Konfiguration der Services (`KafkaConfig`, Retry-Topics) muss in
  der lokalen Ausgabe ausgeschaltet werden (Stufe 2).
- **Modularer Monolith:**
  - Die Services sind heute getrennte Maven-Projekte mit eigener `Application`, eigener Konfiguration und eigenen
    Flyway-Schemas; sie müssten als Module in **einer** Spring-Boot-Anwendung laufen (Bean-Namen, Konfiguration,
    Sicherheit, Ports und REST-Pfade zusammenführen; ein Port statt acht).
  - **Kafka-Abstraktion:** Erzeugen und Empfangen der Events läuft über eine Schnittstelle mit zwei Umsetzungen: **Kafka**
    (Serverbetrieb) und **Ereignisbus im Prozess** (lokal); die Event-DTOs bleiben gleich. Retry und Fehlerziel (DLT) brauchen
    lokal ein Gegenstück (Wiederholung in der Datenbank oder im Speicher, Liste fehlgeschlagener Events).
  - Die STOMP-Push-Signale laufen im selben Prozess weiter.
  - Offen: **eine Codebasis mit zwei Ausgaben** (Server und lokal, z. B. über Maven-Profile und Starter) oder ein getrennter
    Zweig. Die Regel „jeder Service ist eigenständig“ ist geklärt (AGENTS.md): Services bleiben eigenständig und hängen nur von
    `andy-platform` ab (vgl. `andy-tenancy` in TENANCY.md).
- **Eingebettetes PostgreSQL:**
  - Alle Migrationen (Schema je Service, `TEXT[]`, `TIMESTAMP WITH TIME ZONE`, UUID) und Abfragen bleiben unverändert.
  - Kosten: Der Installer wird um das PostgreSQL-Paket je System größer, es ist ein weiterer Prozess (Start, RAM, sauberes
    Beenden bei Absturz). Die App startet und überwacht ihn, legt das Datenverzeichnis an und wählt einen freien Port auf
    `127.0.0.1`; Benutzer und Passwort werden zufällig erzeugt und nur der App bekannt.
  - **Datei-Format und Updates:** Eine neue Hauptversion von PostgreSQL braucht Umzug der Daten (Dump und Einspielen);
    deshalb Version festlegen und Update-Pfad planen. Sicherung: Dump der Schemas.
- **Keine Anmeldung, Token je Start:**
  - Kein Keycloak, keine Issuer-Prüfung; die lokale Ausgabe ersetzt die JWT-Prüfung durch einen Filter, der das Token der
    laufenden App prüft (Header, auch für den WebSocket); ohne gültiges Token antwortet jeder Endpunkt mit `401`. Die
    Oberfläche wird mit dem Token geöffnet (Fenster der Hülle bzw. Start-URL).
  - **Schutz:** Nur `127.0.0.1` (kein Netz), strenge Prüfung von Herkunft (`Origin`/`Host`) gegen DNS-Rebinding und fremde
    Webseiten, keine Cookies ohne `SameSite`. Die Daten liegen unverschlüsselt im Benutzerverzeichnis (Schutz durch die
    Rechte des Systembenutzers); Verschlüsselung der Daten ist eine mögliche Erweiterung.
  - Das Token der Serverausgabe (Keycloak) und das lokale sind zwei Umsetzungen derselben Schnittstelle
    (Authentifizierung), siehe Codebasis.
- **Eine Codebasis, zwei Ausgaben:**
  - Die Fachlogik (Services) bleibt in Modulen; was sich unterscheidet, steht hinter **Schnittstellen** mit je zwei
    Umsetzungen: **Ereignisbus** (Kafka / im Prozess), **Authentifizierung** (Keycloak-JWT / lokales Token), **Konfiguration der
    KI** (Umgebung bzw. Secrets / Einstellungen im Programm), **Datenbank-Start** (extern / eingebettet).
  - Maven-Profile oder Starter bündeln: Serverausgabe = bisherige Services (jede mit eigener `Application`), lokale Ausgabe = ein
    Spring-Boot-Programm (`andy-local`), das alle Module einbindet. Die Regel „jeder Service ist eigenständig“ wird dafür
    neu gefasst (gemeinsame Bausteine in eigenen Modulen, auch für `andy-tenancy` in TENANCY.md).
  - Folge für die Tests: Die Ereignisbus-Schnittstelle bekommt Tests gegen beide Umsetzungen; die Ende-zu-Ende-Tests laufen
    gegen die Serverausgabe und zusätzlich gegen die lokale Ausgabe (ohne Docker-Stack, mit eingebettetem PostgreSQL).
- **Outlook ohne Plugin:**
  - Oberfläche mit **Ablegen** von `.eml`- und `.msg`-Dateien (Outlook-Format, z. B. mit Apache POI HSMF lesen), überwachter
    **Eingangsordner** und IMAP-Abruf wie bisher.
  - Das bisherige Verzeichnis-Verfahren von `andy-mail` bleibt als überwachter Ordner nutzbar; das Plugin entfällt in diesem
    Paket (die lokale Chrome-Erweiterung ist ausdrücklich nicht gewollt).
  - Microsoft-365-Arbeitskonten ohne IMAP-Zugang bleiben auf Ablegen/Weiterleiten angewiesen (Microsoft-OAuth wäre ein späterer
    Weg, braucht die Zustimmung der IT).
- **KI im Programm:** Einstellungsseite (Anbieter, Modell, URL, Schlüssel je Lebensbereich) mit Verbindungstest; lokale
  Modelle über eine OpenAI-kompatible Adresse (Ollama o. ä.). Schlüssel im Schlüsselbund des Betriebssystems
  (Windows Credential Manager, macOS Keychain, Linux Secret Service). Ohne Einstellung keine Analyse (Hinweis im Programm).
  Passt zur Konfiguration durch den Benutzer in TENANCY.md.

## Stand der Umsetzung

- **Stufe 1 (Schnittstellen):** umgesetzt in `andy-platform` (Ereignisbus, Authentifizierung) und in den Services (`MailSources`); die KI (`AiProviders`) liegt seit „Fragen an Andy“ in `andy-platform`, die Wahl des Nutzers im gemeinsamen Schema `andy_ai`; die Server-Ausgabe läuft unverändert.
- **Stufe 2 (`andy-local`):** umgesetzt, siehe [andy-local/README.md](andy-local/README.md). Entscheidung: **ein Prozess, ein
  Kontext je Service** (eigener Class Loader aus dem ausführbaren Jar), Gateway auf einem Port, eingebettetes PostgreSQL von
  zonky; die Oberfläche kennt den Modus `local` (`VITE_AUTH_MODE=local`, Token aus der Adresse `#token=…`).
- **Stufe 3 (Einstellungen):** umgesetzt. KI je Lebensbereich (`/settings/ai` in `andy-core`: Anbieter, Adresse, Modell, Verbindungstest)
  und E-Mail (`/settings/mail` in `andy-mail`: IMAP-Konten mit Verbindungstest, Eingangsordner); Seite „Einstellungen“ in der
  Oberfläche (nur lokal). **Geheimnisse nur im Schlüsselbund:** die Services halten API-Schlüssel und Passwörter nur im Speicher
  (`andy-platform`: `SecretStore`, `PUT /settings/secrets/{name}`), die Hülle übergibt sie nach jedem Start. Ohne Hülle (Browser)
  gelten sie bis zum Neustart. E-Mail-Dateien (`.eml`, `.msg`) lassen sich auf der Schnelleingabe ablegen (`andy-mail`, `POST /emails/files`).
- **Stufe 4 (Hülle):** Entwicklungsstand umgesetzt, siehe [desktop/README.md](desktop/README.md) (Prozess, Token, Fenster, Tray,
  Einzelinstanz, Beenden, Geheimnisse). Noch offen: Machbarkeitstest signiert/notarisiert auf einem Mac.
- Offen: Stufe 5 (Paket: jlink-Laufzeit, Installer, Signierung, Notarisierung, Updates).

## Reihenfolge der Umsetzung

Jede Stufe wird mit dem Benutzer geplant und freigegeben; nichts davon ist ohne Auftrag umzusetzen.

1. **Schnittstellen in allen Services (innen):**
   - **Ereignisbus:** Erzeugen und Empfangen von Events hinter einer Schnittstelle (Kafka und im Prozess), Retry und Fehlerziel
     (DLT) mit lokalem Gegenstück; Tests laufen gegen beide Umsetzungen. Die Event-DTOs bleiben.
   - **Authentifizierung:** JWT-Prüfung (Keycloak) und lokales Token hinter einer Schnittstelle; **Konfiguration der KI** und der
     Mail-Konten hinter einer Schnittstelle (Umgebung/Secrets bzw. Einstellungen in der Datenbank).
   - Gemeinsame Bausteine in eigenen Modulen; Regel „jeder Service ist eigenständig“ in der AGENTS.md neu fassen. Die Serverausgabe
     läuft die ganze Zeit unverändert weiter (E2E-Tests grün).
2. **`andy-local` (Monolith):** alle Module in einem Spring-Boot-Programm, eingebettetes PostgreSQL, Ereignisbus im Prozess, lokales
   Token, ein Port; im Browser lauffähig und mit Ende-zu-Ende-Tests (ohne Docker-Stack). Zusammenführen von Konfiguration,
   Sicherheit, Bean-Namen und REST-Pfaden.
3. **Einstellungen und Quellen:** Einstellungsseiten für KI (Anbieter, Modell, Schlüssel, Verbindungstest, lokale Modelle) und
   IMAP-Konten, Ablegen von `.eml`/`.msg` und überwachter Eingangsordner, Hinweis „ohne KI-Einstellung keine Analyse“. Diese
   Seiten dienen später auch der Mandantenfähigkeit.
4. **Electron-Hülle:** Start und Überwachung von PostgreSQL und Java, Token im Header, Fenster, Tray, Benachrichtigungen,
   Einzelinstanz, Beenden.
5. **Paket:** macOS-Bau (Apple Silicon und Intel), Signierung und Notarisierung, Update-Kanal und automatische Prüfung mit
   Bestätigung, Sicherung vor der Migration, Installation und Aktualisierung auf einem sauberen Mac testen.
6. **Erste Version.** Danach: Windows und Linux, Import von Serverdaten, Datenverschlüsselung, weitere Quellen.

Das Paket entsteht erst am Ende; die Risiken von Signierung, Notarisierung, Begleitprozessen und Updates werden dadurch spät
sichtbar. Gegenmaßnahme: Vor Stufe 4 ein kleiner **Machbarkeitstest** (Electron mit einem Java-Programm und PostgreSQL, signiert und
notarisiert auf einem Mac) als eigene, kurze Aufgabe.

## Offene Fragen

- **macOS-Besonderheiten:** Apple-Entwicklerkonto, Signierung und Notarisierung in der Build-Kette; Intel und Apple Silicon (zwei
  Pakete oder universal); Verhalten des Tray und der Benachrichtigungen (Berechtigung beim ersten Start).
- **Windows und Linux später:** Installer, Signierung, Tray-Unterschiede; die Architektur soll nichts davon ausschließen.
- **Import von Serverdaten:** nicht in der ersten Version; ob und wann (Dump der Schemas oder Export/Import je Service).
- **PostgreSQL-Version und Update** (Dump/Einspielen bei neuer Hauptversion), Größe des Installers.
- **Token:** Wie öffnet die Hülle die Oberfläche mit dem Token (Fenster, Standardbrowser), und was passiert bei einem zweiten
  Start der App (zweite Instanz verhindern).
- **Daten:** Ort (Benutzerverzeichnis), Sicherung, Export und Import, Aktualisierung des Schemas beim Update, Umzug von der
  Serverinstallation in die lokale Ausgabe.
- **Kafka-Quellen** (fremde Cluster): bleiben als Client im Prozess möglich; ob sie lokal angeboten werden.
- **Graph:** `andy-graph` liest die Events im Prozess (Ereignisbus); Neuaufbau aus der Datenbank beim Start.
- **Fragen an Andy:** `andy-ask` liest die Events wie der Graph und die Wahl des KI-Anbieters aus dem gemeinsamen Schema `andy_ai`; die API-Schlüssel gibt die Hülle an `core` **und** `ask` weiter (jeder Service hat seinen eigenen `SecretStore`). Der Antwortstrom (SSE) läuft durch das Gateway, `HttpProxy` reicht jedes Stück sofort weiter.
- **Zuschnitt der ersten Version im Einzelnen** (welche Seiten und Einstellungen genau) und der Machbarkeitstest für die Hülle.
- **Verhältnis zu TENANCY.md:** wie die Schnittstellen (Ereignisbus, Authentifizierung, Konfiguration) später den Mandantenkontext
  aufnehmen, damit die Mandantenfähigkeit keinen zweiten Umbau braucht.
