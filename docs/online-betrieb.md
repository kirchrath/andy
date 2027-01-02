# Andy online bringen: Checkliste

Reihenfolge für das erste Deployment (Heimnetz-Server, Cloudflare Tunnel). Hintergründe stehen in [swarm/AGENTS.md](../swarm/AGENTS.md), die
Entscheidungen in TASK-54. **Nichts davon ist bisher auf einem echten Server erprobt**; die Stellen mit „prüfen“ sind die wahrscheinlichen Stolpersteine.

## 1. Vorbereiten

Alles, was vorher fertig sein muss (Domain, Images, Sicherung, KI, Netz, Geräte): [vorbereitung.md](vorbereitung.md).

## 2. Server

1. **Drei Geräte:** sie sind nach [usb-stick.md](usb-stick.md) installiert und verbunden; jetzt auf Knoten 1 `./setup.sh` in `/opt/andy`.
   Nur ein Gerät: `./setup.sh` im geklonten Repository; ohne Release-Images braucht es dort Java und Node wie in der README.
2. **Tunnel** anlegen (Zero Trust, Networks, Tunnels, Cloudflared), Token kopieren. Öffentlicher Hostname `<Domain>`, Dienst `https://traefik:443`, „No TLS Verify“.
   `admin.<Domain>` **nicht** veröffentlichen. Vorher im Heimnetz prüfen, dass die Anmeldung geht. Dann das Secret anlegen und `./setup.sh` erneut ausführen: `printf '%s' '<Token>' | docker secret create cloudflare_tunnel_token -`.
3. **Prüfen (nur bei einem Gerät, drei nutzen ein Zertifikat für ein Jahr):** Zertifikat für die Domain von step-ca (Traefik-Log); ob der interne Alias einer öffentlichen Domain mit der ACME-Prüfung von step-ca
   funktioniert, ist offen (TASK-54). Zeigt Traefik Fehler, die Prüfung an `step-ca` und den Alias in `swarm/infrastructure.yml` ansehen.
4. **Prüfen von außen** (Handy im Mobilfunknetz): `https://<Domain>/` zeigt die Anmeldung; `https://<Domain>/auth/admin` und `…/api/andy/swagger-ui`
   liefern 418; `https://admin.<Domain>/` ist nicht erreichbar.
5. Betreiber-Konto anlegen (setup.sh bietet es an), Mandant „Familie“ in `https://admin.<Domain>/` (nur im WLAN „Andy-Verwaltung“, siehe [router.md](router.md); ohne den Pi nur im Heimnetz mit hosts-Eintrag) anlegen.

## 3. Anbindungen

1. **KI:** im Mandanten unter Einstellungen den Anbieter und den eigenen Schlüssel eintragen (Ollama nur, wenn der Betreiber ihn beim Mandanten erlaubt hat).
2. **Google:** [docs/google-oauth.md](google-oauth.md); Rückruf `https://<Domain>/api/andy/oauth/callback`.
3. **E-Mail-Versand (SMTP):** bei `./setup.sh` den SMTP-Server eintragen (z. B. Brevo oder Mailgun, Absender-Domain dort verifizieren, siehe `swarm/AGENTS.md`).

## 4. Sicherung in Betrieb nehmen

1. `swarm/backup/andy-backup.env.example` nach `/etc/andy-backup.env` (`chmod 600`), Werte eintragen (nur S3: Zeile `LOCAL_TARGET` entfernen, `sudo aws configure`); `andy-backup.service`/`.timer` installieren
   (Pfad in `ExecStart` anpassen); mit `AGE_RECIPIENT` und `S3_URI` in `usb.env` hat `swarm/usb/connect.sh` das bis auf `sudo aws configure` schon erledigt. Dann `systemctl enable --now andy-backup.timer`; einmal von Hand `systemctl start andy-backup.service`.
2. **Wiederherstellung üben:** ein Archiv mit `swarm/backup/restore.sh` in einer Testumgebung zurückspielen, bevor man sich darauf verlässt.
3. Firewall des Servers: PostgreSQL (7432), Keycloak (7080) und Kafka (7094) nur im Heimnetz; am Router **keine** Ports weiterleiten.

## 5. Überwachung

UptimeRobot-Monitor (Keyword `"status":"UP"`) auf `https://<Domain>/api/andy/actuator/health` anlegen.
