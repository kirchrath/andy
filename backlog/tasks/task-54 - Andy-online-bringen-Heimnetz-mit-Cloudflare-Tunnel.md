---
id: TASK-54
title: Andy online bringen (Heimnetz mit Cloudflare Tunnel)
status: To Do
assignee: []
created_date: '2026-12-11T17:20:23Z'
labels:
  - v1
  - klärung
dependencies: []
ordinal: 54000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Ziel: Andy zeitnah für den Eigengebrauch (ich und Familie, ein Mandant) im Internet erreichbar machen, ohne Kosten außer der Domain. Entscheidungen des Betreibers: Betrieb im Heimnetz (Docker Stack auf einem Knoten) mit **Cloudflare Tunnel** statt offener Ports; eine eigene Domain ist vorhanden (hier `<domain>`, Name noch festzulegen); keine fremden Mandanten, daher sind TASK-15 (Recht) und die Verifizierung der Google-OAuth-App nicht blockierend.

Maßnahmen (Reihenfolge ungefähr in der Umsetzungsreihenfolge):
1. **Domain und Tunnel:** Domain bei Cloudflare (DNS), Tunnel mit `cloudflared` im Stack (eigene Stack-Datei in `swarm/`), öffentliche Hostnamen `<domain>` (Frontend, `/api/andy`, `/auth`) auf Traefik. Der Tunnel beendet TLS bei Cloudflare; WebSocket (STOMP, `/api/andy/ws`) und SSE (Fragen an Andy) müssen durchlaufen (prüfen).
2. **Hostnamen umstellen:** `andy.internal` durch `<domain>` ersetzen: Traefik-Labels, `KC_HOSTNAME`, Realm `andy` (`swarm/keycloak/andy-realm.json`: Weiterleitungs-URIs, Web-Origins), Issuer der Backends, Frontend-Umgebung (`.env.production`), CORS (`app.cors.allowed-origins` im Profil `prod`), `app.web-push.subject`. Intern bleibt step-ca (Backends → Kafka) wie bisher; offen ist, ob ein interner Alias der Domain am Traefik mit Zertifikat von step-ca nötig ist (siehe swarm/AGENTS.md, Backends → Keycloak).
3. **Betreiber-Oberfläche (`admin.<domain>`) nicht öffentlich** erreichbar machen (nur Heimnetz oder Cloudflare Access); Kafka und PostgreSQL nie veröffentlichen.
4. **Mailversand für Keycloak (TASK-36):** SMTP für den Realm `andy`, damit Einladungen und Passwort-Zurücksetzen ankommen.
5. **Google:** OAuth-App im Cloud-Projekt, Redirect-URI `https://<domain>/…` eintragen; Google Calendar API und Google Tasks API aktivieren; Testmodus und Testnutzer beachten (Tokens unverifizierter Apps laufen nach meinem Wissen nach 7 Tagen ab – prüfen, ob das für den Eigengebrauch genügt oder die App „in Produktion“ gesetzt werden muss).
6. **Sicherung:** regelmäßiger Dump der PostgreSQL (Andy-Datenbank und Keycloak) und der Schlüssel (TASK-41: Hauptschlüssel), verschlüsselt nach AWS S3 (günstig, Lebenszyklusregel); Wiederherstellung einmal üben.
7. **Härtung:** Firewall des Hosts (keine eingehenden Ports nötig), Updates, Zugriff auf Docker, Geheimnisse nur als Docker Secrets, Cloudflare-Einstellungen (SSL-Modus, Bot-Schutz).
8. **Betrieb:** Verfügbarkeit hängt am Heimanschluss und Strom; Überwachung (z. B. Healthcheck von außen), Neustart nach Stromausfall (Stack startet automatisch).
9. **Doku:** Betrieb in `swarm/AGENTS.md` und `README.md` ergänzen.

Offen / zu klären: Name der Domain; ob `admin.<domain>` öffentlich oder nur im Heimnetz; Cloudflare als Mitleser des Verkehrs akzeptabel (bei Eigengebrauch voraussichtlich ja); KI-Anbieter für den Betrieb (Ollama im Heimnetz oder Cloud-Anbieter).
<!-- SECTION:DESCRIPTION:END -->
