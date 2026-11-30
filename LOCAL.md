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
| **KI** | **Eigener Schlüssel oder lokales Modell** (z. B. Ollama), **im Programm einstellbar** je Lebensbereich; Schlüssel im Schlüsselbund des Betriebssystems. |

## Folgen der Entscheidungen (zu klären und zu planen)

- **Desktop-Hülle:** Fenster und Tray (auch Benachrichtigungen, wenn kein Browser-Tab offen ist), Autostart, Java-Laufzeit
  mitliefern (z. B. `jlink`/`jpackage`) oder eine Hülle (Tauri/Electron) um den Prozess. Welche Hülle: offen.
- **Modularer Monolith:**
  - Die Services sind heute getrennte Maven-Projekte mit eigener `Application`, eigener Konfiguration und eigenen
    Flyway-Schemas; sie müssten als Module in **einer** Spring-Boot-Anwendung laufen (Bean-Namen, Konfiguration,
    Sicherheit, Ports und REST-Pfade zusammenführen; ein Port statt acht).
  - **Kafka-Abstraktion:** Erzeugen und Empfangen der Events läuft über eine Schnittstelle mit zwei Umsetzungen: **Kafka**
    (Serverbetrieb) und **Ereignisbus im Prozess** (lokal); die Event-DTOs bleiben gleich. Retry und Fehlerziel (DLT) brauchen
    lokal ein Gegenstück (Wiederholung in der Datenbank oder im Speicher, Liste fehlgeschlagener Events).
  - Die STOMP-Push-Signale laufen im selben Prozess weiter.
  - Offen: **eine Codebasis mit zwei Ausgaben** (Server und lokal, z. B. über Maven-Profile und Starter) oder ein getrennter
    Zweig. Die Regel „jeder Service ist eigenständig“ ist dafür zu klären (vgl. `andy-tenancy` in TENANCY.md).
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

## Offene Fragen

- **Hülle und Plattformen:** Welche Hülle (jpackage allein, Tauri, Electron) und welche Systeme zuerst; Installer, Signierung
  (Windows/macOS), Aktualisierung.
- **PostgreSQL-Version und Update** (Dump/Einspielen bei neuer Hauptversion), Größe des Installers.
- **Token:** Wie öffnet die Hülle die Oberfläche mit dem Token (Fenster, Standardbrowser), und was passiert bei einem zweiten
  Start der App (zweite Instanz verhindern).
- **Daten:** Ort (Benutzerverzeichnis), Sicherung, Export und Import, Aktualisierung des Schemas beim Update, Umzug von der
  Serverinstallation in die lokale Ausgabe.
- **Kafka-Quellen** (fremde Cluster): bleiben als Client im Prozess möglich; ob sie lokal angeboten werden.
- **Graph:** `andy-graph` liest die Events im Prozess (Ereignisbus); Neuaufbau aus der Datenbank beim Start.
- **Umfang der ersten Version** und Reihenfolge der Umsetzung.
