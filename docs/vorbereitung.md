# Vor dem ersten Deployment: Checkliste

Was fertig sein muss, **bevor** auf den Geräten zum ersten Mal `./setup.sh` läuft. Gilt für drei Geräte, `andy.kirchrath.de` und den Cloudflare
Tunnel. Danach geht es mit [online-betrieb.md](online-betrieb.md) weiter.

Abhaken: `[ ]` durch `[x]` ersetzen. Keine Passwörter, Tokens oder Schlüssel eintragen, das Repository ist öffentlich.

**Reihenfolge:** Die Abschnitte 1 bis 4 gehen ohne die Geräte. Mit dem DNS-Umzug anfangen, er braucht wegen der Wartezeiten mehrere Tage.

## 1. Domain und Konten

- [ ] DNS von `kirchrath.de` liegt bei Cloudflare: [dns-umzug.md](dns-umzug.md), Abschnitte 1 bis 5. In Cloudflare steht die Domain auf **Active**
- [ ] Brevo: Domain verifiziert ([dns-umzug.md](dns-umzug.md), Abschnitt 6) und unter *Settings, SMTP & API* einen **SMTP-Schlüssel** erzeugt (kein API-Schlüssel)
- [ ] Zwei-Faktor-Anmeldung bei Cloudflare, GitHub, Brevo und domainprovider.de eingeschaltet
- [ ] Passwort-Manager bereit. `setup.sh` zeigt Hauptschlüssel, Keycloak-Admin-Passwort und CA-Passwort nur **einmal**

Der Tunnel selbst kommt erst beim Deployment.

## 2. Release-Images

Drei Geräte brauchen Images aus einer Registry, lokal gebaute gehen nur mit einem Gerät.

- [ ] Alles, was ins erste Release soll, ist in `main`
- [ ] Version **`1.0.0-rc.1`** (Probelauf) als Tag gepusht: `git tag v1.0.0-rc.1 && git push origin v1.0.0-rc.1`. Läuft alles auf den Geräten, folgt `1.0.0`
- [ ] Workflow `release` auf GitHub ist grün. Er ist noch nie gelaufen, also Zeit für Korrekturen einplanen
- [ ] Alle fünf Pakete auf **Public** gestellt (Paket öffnen, *Package settings*, *Change visibility*). GitHub legt sie privat an, und Public lässt
  sich nicht zurücknehmen: `andy`, `andy-admin`, `andy-frontend`, `andy-admin-frontend`, `andy-postgres`
- [ ] Ohne Anmeldung geprüft, je Paket: `docker logout ghcr.io && docker pull --platform linux/amd64 ghcr.io/kirchrath/<Paket>:1.0.0-rc.1`

## 3. Sicherung

Ziel ist **AWS S3**, ohne zweiten Rechner. Jedes Gerät behält zusätzlich seine eigenen Archive der letzten 14 Tage.

- [ ] age-Schlüsselpaar auf dem eigenen Rechner erzeugt: `age-keygen -o andy-backup.key`. Der private Schlüssel liegt an **zwei** Orten, keiner davon auf
  den drei Geräten. Ohne ihn ist jede Sicherung wertlos
- [ ] AWS S3: Bucket mit gesperrtem öffentlichem Zugriff und Lebenszyklusregel, IAM-Benutzer nur mit `s3:PutObject`
- [ ] Zugangsschlüssel des IAM-Benutzers im Passwort-Manager. Auf jedem Gerät richtet ihn später `sudo aws configure` ein, die Sicherung läuft als `root`
- [ ] Zum **Zurückspielen** einen eigenen Weg geprüft (AWS-Konsole oder zweiter Benutzer mit Lesezugriff), der Benutzer der Geräte darf nicht lesen

## 4. KI auf dem MacBook

- [ ] Ollama installiert, Modell geladen: `ollama pull gemma4:26b`. Alternative, falls die Ergebnisse nicht reichen: `gemma4:31b`,
  voraussichtlich gründlicher, aber langsamer (eine Antwort darf höchstens 120 Sekunden dauern). Beide sind etwa 16 bis 20 GB groß; gewechselt wird
  in den Einstellungen des Mandanten
- [ ] Ollama im Heimnetz erreichbar: `launchctl setenv OLLAMA_HOST "0.0.0.0:11434"`, dann Ollama neu starten. Nach einem Neustart des MacBooks ist die
  Einstellung weg und muss erneut gesetzt werden
- [ ] Ollama hat keine Anmeldung: Port 11434 nur im Heimnetz, nie am Router weiterleiten. In fremden Netzen Ollama beenden
- [ ] Feste IP-Adresse für das MacBook am Router. In Andy die **IP-Adresse** eintragen (`http://<IP>:11434`), Namen auf `.local` finden die Container nicht
- [ ] Von einem anderen Rechner geprüft: `curl http://<IP>:11434/api/tags` nennt das Modell

Schläft das MacBook, warten die Eingaben.

## 5. Heimnetz

- [ ] Fünf feste IP-Adressen im selben Netz, alle außerhalb des dynamischen DHCP-Bereichs oder dort reserviert:

  | Wofür | IP-Adresse |
  |---|---|
  | Knoten 1 (hier läuft immer `./setup.sh`) | |
  | Knoten 2 | |
  | Knoten 3 | |
  | gemeinsame Adresse (keepalived, keinem Gerät zugewiesen) | |
  | MacBook (Ollama) | |

- [ ] Alle drei Geräte per Kabel am selben Switch, nicht im Gastnetz
- [ ] Am Router ist **kein** Port auf die Geräte weitergeleitet, der Tunnel braucht keinen

## 6. Geräte (auf allen dreien)

- [ ] BIOS: Gerät startet nach einem Stromausfall von selbst
- [ ] Debian (stable, 64 Bit, `amd64`) ohne grafische Oberfläche, mit SSH-Server und aktuellen Updates
- [ ] Unterschiedliche Rechnernamen, Ruhezustand aus: `sudo systemctl mask sleep.target suspend.target hibernate.target`
- [ ] Zeitzone gesetzt und Uhr synchron: `sudo timedatectl set-timezone Europe/Berlin`, dann zeigt `timedatectl` „System clock synchronized: yes“
- [ ] SSH nur mit Schlüssel
- [ ] Docker Engine aus der Paketquelle von Docker (nicht das Paket `docker.io` von Debian), beim Systemstart aktiv
- [ ] Werkzeuge: `sudo apt install git jq curl openssl age awscli`
- [ ] Repository geklont, auf allen Geräten am selben Ort und auf dem Tag des Release: `git checkout v1.0.0-rc.1`
- [ ] Zwischen den Geräten offen: TCP 2377 und 7946, UDP 7946 und 4789, IP-Protokolle **50** (verschlüsselte Netze) und **112** (keepalived)

## 7. Verbund und Netztest

- [ ] Die Geräte sind verbunden: [swarm/AGENTS.md, Drei Knoten](../swarm/AGENTS.md#drei-knoten), nur Schritt 2. `docker node ls` zeigt dreimal `Ready` und bei
  „Manager Status“ `Leader` oder `Reachable`
- [ ] Verschlüsseltes Netz geprüft. Ist Protokoll 50 gesperrt, erreichen sich die Knoten nicht und Andy startet nicht:

  ```bash
  # Knoten 1
  docker network create --driver overlay --attachable --opt encrypted netztest
  # Knoten 2, danach ebenso auf Knoten 3
  docker run --detach --rm --name netztest --network netztest alpine:3.23 sleep 600
  # Knoten 1: erwartet „0% packet loss“
  docker run --rm --network netztest alpine:3.23 ping -c 3 netztest
  # Knoten 2 bzw. 3: aufräumen, bevor der nächste an der Reihe ist
  docker rm -f netztest
  # zum Schluss Knoten 1
  docker network rm netztest
  ```

## 8. Antworten für `setup.sh` bereitlegen

| Frage | Antwort |
|---|---|
| Domain | `andy.kirchrath.de` |
| Anzahl der Knoten | `3` (später nicht änderbar) |
| Registry | `ghcr.io/kirchrath/` (mit Schrägstrich am Ende) |
| Version der Release-Images | `1.0.0-rc.1` (ohne `v`) |
| SMTP-Server und Port | `smtp-relay.brevo.com`, `587` |
| Absenderadresse | die in Brevo verifizierte |
| SMTP-Benutzer | „Login“ in Brevo unter *SMTP & API* |
| SMTP-Passwort | der SMTP-Schlüssel aus Abschnitt 1 |
| Andy-Konto und Betreiber-Konto | je Benutzername, E-Mail, Name und ein eigenes Passwort |

Für keepalived zusätzlich ein Passwort aus höchstens 8 Buchstaben und Ziffern, auf allen Geräten dasselbe.

## Fertig, wenn

- [ ] `docker node ls` zeigt drei bereite Manager, und der Netztest war von Knoten 1 zu Knoten 2 **und** 3 erfolgreich
- [ ] alle fünf Images lassen sich ohne Anmeldung ziehen
- [ ] die Antworten aus Abschnitt 8 liegen bereit

Weiter mit [online-betrieb.md](online-betrieb.md), Abschnitt 2.

## Kann warten

Google-Anbindung ([google-oauth.md](google-oauth.md)) und Überwachung mit UptimeRobot: beide erst, wenn Andy läuft.

## Quellen

- [Ollama: FAQ](https://docs.ollama.com/faq)
- [GitHub: Sichtbarkeit von Paketen](https://docs.github.com/en/packages/learn-github-packages/configuring-a-packages-access-control-and-visibility)
- [Ollama: Gemma 4](https://ollama.com/library/gemma4)
- [Brevo: SMTP](https://developers.brevo.com/docs/smtp-integration)
