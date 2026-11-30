# Mandantenfähigkeit (Andy als Service für Dritte)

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
- **Mandanten anlegen und löschen:** Ablauf (Schemas, Kafka-Daten, Graph), Export und Löschung nach DSGVO.
- **Weitere Konfiguration je Mandant:** E-Mail-Konten (IMAP-Passwörter), fremde Kafka-Cluster, Outlook-Quelle (das Plugin
  schreibt heute in ein lokales Verzeichnis; für Dritte braucht es einen Upload-Endpunkt mit Token), Lebensbereiche.
- **Hintergrundjobs:** Mailabruf, Kafka-Reader und Klassifizierung je Mandant mit fairer Verteilung (kein
  Dauerlauf eines Mandanten auf Kosten der anderen).
- **Betrieb:** Onboarding, Abrechnung und Tarife, Limits (Mails, Eingaben), Überwachung und Backups je Mandant,
  öffentliche TLS-Zertifikate statt step-ca, Datenschutz (AV-Vertrag, Hosting in der EU).
- **Reihenfolge der Umsetzung:** zuerst Mandant im Token und im Event sowie das Schema-Routing im Service mit dem
  einfachsten Datenmodell (z. B. `andy-project`), dann die übrigen Services, dann KI-Konfiguration und Oberfläche.
