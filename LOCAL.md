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
- **Eingebettete Datenbank:** Der Code nutzt PostgreSQL-Eigenheiten (z. B. `TEXT[]`, `TIMESTAMP WITH TIME ZONE`, UUID,
  Flyway-Skripte je Service). Eingebettetes PostgreSQL erhält die Kompatibilität, SQLite/H2 bräuchte Anpassungen der
  Migrationen und Abfragen. Entscheidung offen.
- **Kein Keycloak:** Einzelbenutzer; die Oberfläche hört nur auf `127.0.0.1` und schützt sich gegen fremde Seiten im Browser
  (z. B. zufälliges Token je Start oder lokale Sitzung). Ob eine Anmeldung (PIN/Passwort) nötig ist: offen.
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
- **Datenbank:** Eingebettetes PostgreSQL oder SQLite/H2.
- **Anmeldung lokal:** keine, Token je Start oder PIN/Passwort.
- **Daten:** Ort (Benutzerverzeichnis), Sicherung, Export und Import, Aktualisierung des Schemas beim Update, Umzug von der
  Serverinstallation in die lokale Ausgabe.
- **Kafka-Quellen** (fremde Cluster): bleiben als Client im Prozess möglich; ob sie lokal angeboten werden.
- **Graph:** `andy-graph` liest die Events im Prozess (Ereignisbus); Neuaufbau aus der Datenbank beim Start.
- **Umfang der ersten Version** und Reihenfolge der Umsetzung.
