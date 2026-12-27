# Andy online bringen: Checkliste

Reihenfolge für das erste Deployment (Heimnetz-Server, Cloudflare Tunnel). Hintergründe stehen in [swarm/AGENTS.md](../swarm/AGENTS.md), die
Entscheidungen in TASK-54. **Nichts davon ist bisher auf einem echten Server erprobt**; die Stellen mit „prüfen“ sind die wahrscheinlichen Stolpersteine.

## 1. Vorbereiten (einmalig, außerhalb des Servers)

1. **Domain** bei Cloudflare einbinden: Nameserver der Domain auf Cloudflare umstellen (Voraussetzung für den Tunnel). Schritt für Schritt:
   [dns-umzug.md](dns-umzug.md).
2. **Tunnel** anlegen (Zero Trust, Networks, Tunnels, Cloudflared), Token kopieren. Öffentlicher Hostname `<Domain>`, Dienst `https://traefik:443`, „No TLS Verify“.
   `admin.<Domain>` **nicht** veröffentlichen.
3. **Sicherung:** age-Schlüsselpaar erzeugen (`age-keygen -o andy-backup.key`), den **privaten** Schlüssel offline verwahren, nur den öffentlichen auf den Server.
   S3-Bucket mit Lebenszyklusregel und IAM-Benutzer nur mit `s3:PutObject`; zweiten Rechner mit SSH-Zugang für `rsync` bereitstellen.
4. **Überwachung:** UptimeRobot-Monitor (Keyword `"status":"UP"`) auf `https://<Domain>/api/andy/actuator/health` anlegen, sobald Andy läuft.

## 2. Server

1. **Drei Geräte:** zuerst die Schritte in [swarm/AGENTS.md, Drei Knoten](../swarm/AGENTS.md#drei-knoten); Images aus der Registry sind dann Pflicht.
   Repository klonen, Docker und Java/Node wie in der README; `./setup.sh` (fragt Anzahl der Knoten, `ANDY_DOMAIN`, Registry und Kafka-Adresse).
   Mit Release-Images: `ANDY_REGISTRY=ghcr.io/<besitzer>/`, Release-Version eintragen; vorher einen Tag `v<Version>` pushen und den Workflow abwarten
   (private Pakete: `docker login ghcr.io`).
2. Secret für den Tunnel anlegen und `./setup.sh` erneut ausführen: `printf '%s' '<Token>' | docker secret create cloudflare_tunnel_token -`.
3. **Prüfen (nur bei einem Gerät, drei nutzen ein Zertifikat für ein Jahr):** Zertifikat für die Domain von step-ca (Traefik-Log); ob der interne Alias einer öffentlichen Domain mit der ACME-Prüfung von step-ca
   funktioniert, ist offen (TASK-54). Zeigt Traefik Fehler, die Prüfung an `step-ca` und den Alias in `swarm/infrastructure.yml` ansehen.
4. **Prüfen von außen** (Handy im Mobilfunknetz): `https://<Domain>/` zeigt die Anmeldung; `https://<Domain>/auth/admin` und `…/api/andy/swagger-ui`
   liefern 418; `https://admin.<Domain>/` ist nicht erreichbar.
5. Betreiber-Konto anlegen (setup.sh bietet es an), Mandant „Familie“ in `https://admin.<Domain>/` (nur Heimnetz, hosts-Eintrag) anlegen.

## 3. Anbindungen

1. **KI:** im Mandanten unter Einstellungen den Anbieter und den eigenen Schlüssel eintragen (Ollama nur, wenn der Betreiber ihn beim Mandanten erlaubt hat).
2. **Google:** [docs/google-oauth.md](google-oauth.md); Rückruf `https://<Domain>/api/andy/oauth/callback`.
3. **E-Mail-Versand (SMTP):** bei `./setup.sh` den SMTP-Server eintragen (z. B. Brevo oder Mailgun, Absender-Domain dort verifizieren, siehe `swarm/AGENTS.md`).

## 4. Sicherung in Betrieb nehmen

1. `swarm/backup/andy-backup.env.example` nach `/etc/andy-backup.env` (`chmod 600`), Werte eintragen; `andy-backup.service`/`.timer` installieren
   (Pfad in `ExecStart` anpassen), `systemctl enable --now andy-backup.timer`; einmal von Hand `systemctl start andy-backup.service`.
2. **Wiederherstellung üben:** ein Archiv mit `swarm/backup/restore.sh` in einer Testumgebung zurückspielen, bevor man sich darauf verlässt.
3. Firewall des Servers: PostgreSQL (7432), Keycloak (7080) und Kafka (7094) nur im Heimnetz; am Router **keine** Ports weiterleiten.
