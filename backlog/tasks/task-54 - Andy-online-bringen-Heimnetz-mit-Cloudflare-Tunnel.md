---
id: TASK-54
title: Andy online bringen (Heimnetz mit Cloudflare Tunnel)
status: In Progress
assignee: []
created_date: '2026-12-11T17:20:23Z'
updated_date: '2027-01-02T14:12:35Z'
labels:
  - v1
  - klärung
dependencies: []
ordinal: 54000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Ziel: Andy zeitnah für den Eigengebrauch (ich und Familie, ein Mandant) im Internet erreichbar machen, mit möglichst geringen Kosten (nur die Domain). Keine fremden Mandanten; daher sind TASK-15 (Recht) und die Verifizierung der Google-App nicht blockierend.

## Entscheidungen (vom Betreiber getroffen)

- **Betrieb:** Heimnetz, Docker Stack auf einem Knoten wie bisher; erreichbar über **Cloudflare Tunnel** (`cloudflared` im Stack), keine offenen Ports am Router. Domain: eigene Domain bei Cloudflare (Name noch nicht festgelegt, hier `<domain>`).
- **Betreiber-Oberfläche** (`admin.<domain>`): **nur im Heimnetz** (kein öffentlicher Hostname). Kafka und PostgreSQL werden nie veröffentlicht.
- **Intern:** Die Domain zeigt im Stack per Netzwerk-Alias auf Traefik, das Zertifikat dafür stellt `step-ca` aus (wie heute mit `andy.internal`); außen übernimmt Cloudflare das öffentliche Zertifikat.
- **KI:** Cloud-Anbieter für alle Mandanten; **jeder Mandant trägt seinen eigenen Schlüssel** ein (wie heute). **Ollama** kann der Betreiber je Mandant freischalten: ein Schalter in `andy-admin`, die Adresse trägt der Mandant frei ein (siehe TASK-55; bekanntes Risiko: ein Mandant könnte Andy auf interne Adressen lenken, bei Eigengebrauch angenommen).
- **Google:** OAuth-App auf „In Produktion“, **unverifiziert** (Tokens laufen nicht nach 7 Tagen ab, Google zeigt beim Anmelden einmal die Warnung „nicht verifiziert“). Google Calendar API und Google Tasks API im Cloud-Projekt aktivieren; Redirect-URI auf `<domain>` setzen.
- **Sicherung:** täglicher verschlüsselter Dump (Andy-Datenbank und Keycloak-Datenbank) plus Hauptschlüssel, **zweifach**: lokale Kopie auf einem zweiten Rechner im Heimnetz und eine externe Kopie in **AWS S3** (Lebenszyklusregel). Wiederherstellung einmal üben (siehe TASK-41 für den Hauptschlüssel).
- **Überwachung:** **externer Healthcheck** (kostenloser Dienst ruft `/healthz` und die Anmeldeseite von außen auf, Meldung per Mail oder Push). Der Stack startet nach Stromausfall automatisch (Docker, Neustart-Richtlinie).
- **Auslieferung:** **öffentliche Registry `ghcr.io`** (GitHub Container Registry). Gebaut und veröffentlicht wird **nur bei Release-Tags** (z. B. `v1.0.0`) in GitHub Actions mit Tests; der Server zieht die Images und aktualisiert per `docker stack deploy`. Das ändert die bisherige Entscheidung „Container-Registry: keine“ (AGENTS.md, Abschnitt Betrieb, und swarm/AGENTS.md) und gehört bei der Umsetzung dorthin. Die Images enthalten nur Code, keine Geheimnisse; das Repository und die Images werden dafür öffentlich oder die Pulls brauchen ein Zugangstoken – offen, siehe unten.

## Maßnahmen (ungefähr in Umsetzungsreihenfolge)

1. **Domain und Tunnel:** Domain bei Cloudflare, Tunnel mit `cloudflared` in einer eigenen Stack-Datei in `swarm/`, öffentliche Hostnamen auf Traefik (Frontend, `/api/andy`, `/auth`). WebSocket (STOMP `/api/andy/ws`) und SSE („Fragen an Andy“) müssen durchlaufen (prüfen).
2. **Hostnamen umstellen:** `andy.internal` durch `<domain>` ersetzen: Traefik-Labels, `KC_HOSTNAME`, Realm `andy` (`swarm/keycloak/andy-realm.json`: Weiterleitungs-URIs, Web-Origins), Issuer der Backends, Frontend (`.env.production`), CORS (`app.cors.allowed-origins`, Profil `prod`), `app.web-push.subject`. `admin.andy.internal` bleibt für die Verwaltung im Heimnetz.
3. **Release-Build:** GitHub-Actions-Workflow bei Tags: Tests, Jib-Images für `andy`, `andy-admin` und das Frontend, Veröffentlichung auf `ghcr.io` (Versions-Tag und `latest`); die Stack-Dateien nennen die Images mit Version statt lokal gebaut; Anleitung für das Aktualisieren auf dem Server.
4. **Mailversand für Keycloak (TASK-36):** SMTP für den Realm `andy` (Einladungen, Passwort zurücksetzen).
5. **Google:** App auf „In Produktion“ setzen, APIs aktivieren, Redirect-URIs eintragen; in Andy für den Mandanten die OAuth-App eintragen.
6. **Sicherung:** Skript und Zeitplan für den Dump (lokal und nach S3, verschlüsselt), Aufbewahrung, Wiederherstellung üben.
7. **Härtung:** Firewall des Hosts (keine eingehenden Ports nötig), Updates des Hosts, Zugriff auf Docker, Geheimnisse nur als Docker Secrets, Cloudflare-Einstellungen (SSL-Modus, Bot-Schutz).
8. **Überwachung:** externen Healthcheck einrichten; die Betriebsdaten (Verfügbarkeit hängt am Heimanschluss und Strom) festhalten.
9. **Doku:** Betrieb in `swarm/AGENTS.md`, `AGENTS.md` (Registry) und `README.md` ergänzen.

## Offen

- Name der Domain.
- Zugriff auf die Images auf `ghcr.io`: öffentlich (kein Token auf dem Server) oder privat mit Token.
- Ob `step-ca` für den internen Alias der öffentlichen Domain ohne Änderung funktioniert (zu Beginn von Schritt 2 prüfen).
- Welcher Cloud-KI-Anbieter für den Betrieb zuerst eingerichtet wird.
- Welcher Dienst für den externen Healthcheck.
<!-- SECTION:DESCRIPTION:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Schritt 6 (Sicherung): Skripte, systemd-Einheiten und Test unter swarm/backup/, Beschreibung in swarm/AGENTS.md (Abschnitt Sicherung). Offen: Einrichten auf dem Server (age-Schlüsselpaar, SSH-Ziel, S3-Bucket mit IAM-Benutzer und Lebenszyklusregel), Wiederherstellung einmal üben. Hinweis: swarm/AGENTS.md nennt als spätere Ausbaustufe Nameserver bei deSEC mit Let's Encrypt; für Cloudflare Tunnel muss die DNS-Zone der Domain bei Cloudflare liegen – beim Umzug der Nameserver prüfen.

Schritt 1 (Tunnel): swarm/tunnel.yml, Einbindung in setup.sh über das Secret cloudflare_tunnel_token, Beschreibung in swarm/AGENTS.md. Nicht auf einem Server geprüft; Image-Version prüfen.

Schritt 2 (Domain): ANDY_DOMAIN in setup.sh und allen Stack-Dateien, Frontends ohne feste Domain (Pfad-Authority), configure.sh setzt Client-Adressen. Nicht gegen einen echten Stack geprüft (Frontend-Tests grün); step-ca für die öffentliche Domain als interner Alias offen.

Schritt 3 (Release): .github/workflows/release.yml, ANDY_REGISTRY in den Stack-Dateien, Doku in swarm/AGENTS.md. Workflow nie gelaufen; setup.sh-Anbindung und AGENTS.md-Entscheidung offen.

Registry in setup.sh: ANDY_REGISTRY/ANDY_RELEASE (interaktiv), kein Build, --with-registry-auth. Nicht geprüft.

Schritt 5 (Google): Anleitung docs/google-oauth.md (APIs aktivieren, In Produktion, Rückruf-Adresse). Von mir nicht gegen Google geprüft.

Schritt 7 (Absicherung): Traefik-Regeln gegen Tunnel-Zugriff auf Keycloak-Admin, API-Doku, Actuator und admin.<Domain>; Hinweise in swarm/AGENTS.md. Ungeprüft. Offen: Anmelde-Sperre in Keycloak prüfen, Rate-Limit.

Schritt 8 (Monitoring): UptimeRobot-Keyword-Monitor auf /api/andy/actuator/health dokumentiert (swarm/AGENTS.md); actuator/health von der Tunnel-Sperre ausgenommen. Konto/Monitor vom Betreiber anzulegen.

Schritt 9 (Doku): AGENTS.md, swarm/AGENTS.md und README an Domain, Tunnel und optionale Registry angepasst. Offen: Schritt 4 (SMTP, TASK-36) und alles Ungeprüfte (Tunnel, Traefik-Regeln, Workflow, Sicherung auf echtem Server).

Checkliste für das erste Deployment: docs/online-betrieb.md.

Schritt 4 (SMTP, TASK-36) umgesetzt, ungeprüft.

Entscheidungen vom 27.12.2026: sofort online über den Cloudflare Tunnel; Domain andy.kirchrath.de (DNS zieht von deSEC zu Cloudflare, Checkliste docs/dns-umzug.md); Images öffentlich auf ghcr.io; erster KI-Anbieter ist Ollama auf einem Laptop im Heimnetz (Warten bei Nichterreichbarkeit: eigene Aufgabe TASK-57); E-Mail über Brevo; Keycloak sperrt nach 10 Fehlversuchen für 1 bis 15 Minuten; Betrieb ausfallsicher auf drei Knoten (TASK-56).

Behoben: setup.sh legte das Secret kafka_andy_password unter falschem Namen an und das Betreiber-Konto im falschen Realm ohne Rolle operator; Test swarm/setup.test.sh (echtes Keycloak). Sperre nach Fehlversuchen in beiden Realms eingeschaltet und geprüft (Einstellung, nicht das Verhalten). Release-Workflow baut die Images erst nach den Tests; der Workflow selbst ist weiter nie gelaufen.

Vorbereitung vor dem ersten Deployment: docs/vorbereitung.md. Noch festzulegen: Version des ersten Release, IP-Adressen, Ziele der Sicherung, Ollama-Modell, Debian oder Ubuntu.

Entschieden: erstes Release 1.0.0-rc.1, Debian auf den drei Geräten, Ollama-Modell Gemma 4, Sicherung nur nach AWS S3 (kein zweiter Rechner). Offen: Gemma 4 mit 26B oder 31B, IP-Adressen.

Entschieden: Ollama-Modell gemma4:26b, Alternative gemma4:31b (docs/vorbereitung.md). Offen bleiben die IP-Adressen.

Entschieden am 02.01.2027: Ollama läuft auf einem eigenen KI-Server (GMKtec EVO-X3, Ryzen AI Max+ 395, 128 GB, Ubuntu 24.04 LTS) statt auf dem MacBook; die drei HP-Geräte bleiben die Knoten. Einrichtung: docs/vorbereitung.md, Abschnitt 4.
<!-- SECTION:NOTES:END -->
