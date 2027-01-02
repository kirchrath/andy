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
- [ ] Version **`1.0.0-rc.2`** (Probelauf) als Tag gepusht: `git tag v1.0.0-rc.2 && git push origin v1.0.0-rc.2`. Läuft alles auf den Geräten, folgt `1.0.0`
- [ ] Workflow `release` auf GitHub ist grün. Er ist noch nie gelaufen, also Zeit für Korrekturen einplanen
- [ ] Alle fünf Pakete auf **Public** gestellt (Paket öffnen, *Package settings*, *Change visibility*). GitHub legt sie privat an, und Public lässt
  sich nicht zurücknehmen: `andy`, `andy-admin`, `andy-frontend`, `andy-admin-frontend`, `andy-postgres`
- [ ] Ohne Anmeldung geprüft, je Paket: `docker logout ghcr.io && docker pull --platform linux/amd64 ghcr.io/kirchrath/<Paket>:1.0.0-rc.2`

## 3. Sicherung

Ziel ist **AWS S3**, ohne zweiten Rechner. Jedes Gerät behält zusätzlich seine eigenen Archive der letzten 14 Tage.

- [ ] age-Schlüsselpaar auf dem eigenen Rechner erzeugt: `age-keygen -o andy-backup.key`. Der private Schlüssel liegt an **zwei** Orten, keiner davon auf
  den drei Geräten. Ohne ihn ist jede Sicherung wertlos
- [ ] AWS S3: Bucket mit gesperrtem öffentlichem Zugriff und Lebenszyklusregel, IAM-Benutzer nur mit `s3:PutObject`
- [ ] Zugangsschlüssel des IAM-Benutzers im Passwort-Manager. Auf jedem Gerät richtet ihn später `sudo aws configure` ein, die Sicherung läuft als `root`
- [ ] Zum **Zurückspielen** einen eigenen Weg geprüft (AWS-Konsole oder zweiter Benutzer mit Lesezugriff), der Benutzer der Geräte darf nicht lesen

## 4. KI-Server

Eigenes Gerät neben den drei Knoten: GMKtec EVO-X3 (Ryzen AI Max+ 395, 128 GB) mit **Ubuntu 24.04 LTS**, nur für Ollama und **nicht** im Swarm. Fällt es aus,
läuft Andy weiter, nur die Eingaben warten. Noch nicht auf dem Gerät erprobt.

- [ ] Ubuntu Server 24.04 LTS installiert, Anmeldung mit SSH-Schlüssel, im BIOS „nach Stromausfall einschalten“ gewählt (falls vorhanden)
- [ ] AMD-Treiber ROCm 7 nach der Anleitung von AMD für **Ryzen** eingerichtet, danach neu gestartet
- [ ] Ollama installiert (`curl -fsSL https://ollama.com/install.sh | sh`), es startet als Dienst mit dem Gerät
- [ ] Mit `sudo systemctl edit ollama` eingetragen, danach `sudo systemctl restart ollama`:

  ```ini
  [Service]
  Environment="OLLAMA_HOST=0.0.0.0:11434"
  Environment="OLLAMA_KEEP_ALIVE=-1"
  Environment="OLLAMA_CONTEXT_LENGTH=32768"
  ```

  Ollama ist damit im Heimnetz erreichbar, behält das Modell im Speicher und reserviert nicht den vollen Kontext von 256k, den es bei so viel Speicher sonst wählt
- [ ] Modell geladen: `ollama pull gemma4:26b`. Zum Vergleich `qwen3.6:35b`, voraussichtlich gründlicher, aber langsamer `gemma4:31b`. Gewechselt wird in den
  Einstellungen des Mandanten
- [ ] Nach einer Frage (`ollama run gemma4:26b "Hallo"`) zeigt `ollama ps` **100% GPU**. Sonst rechnet der Prozessor, und Antworten können die Grenze von 120 Sekunden
  überschreiten
- [ ] Ollama hat keine Anmeldung, deshalb nur die drei Knoten zulassen und den Port nie am Router weiterleiten:
  `sudo ufw allow OpenSSH`, je Knoten `sudo ufw allow from <IP> to any port 11434 proto tcp`, dann `sudo ufw enable`
- [ ] Bei der Installation die feste IP-Adresse aus Abschnitt 5 vergeben. In Andy die **IP-Adresse** eintragen (`http://<IP>:11434`), Namen auf `.local` finden die Container nicht
- [ ] Sobald die Knoten laufen, von einem davon geprüft: `curl http://<IP>:11434/api/tags` nennt das Modell

## 5. Heimnetz

Ein eigener Router (Raspberry Pi 3) trennt Andy vom Heimnetz: [router.md](router.md). Er muss laufen, bevor die Geräte installiert werden.

- [ ] SD-Karte und Ersatzkarte beschrieben, Pi angeschlossen, WLAN „Andy-Verwaltung“ geprüft
- [ ] 4G-Router als Reserve: zweiter USB-Adapter am Pi, `MOBILE_MAC` eingetragen, Umschaltung einmal geprüft
- [ ] Feste Adressen übernommen, sie stehen schon in `usb.env.example`:

  | Wofür | IP-Adresse |
  |---|---|
  | Knoten 1 (hier läuft immer `./setup.sh`) | `192.168.77.11` |
  | Knoten 2 | `192.168.77.12` |
  | Knoten 3 | `192.168.77.13` |
  | gemeinsame Adresse (keepalived, keinem Gerät zugewiesen) | `192.168.77.10` |
  | KI-Server (Ollama) | `192.168.77.20` |

- [ ] Alle drei Geräte und der KI-Server per Kabel am Switch hinter dem Pi
- [ ] Am Router des Internetanschlusses ist **kein** Port weitergeleitet, der Tunnel braucht keinen

## 6. Geräte einrichten und verbinden

Alles nach [usb-stick.md](usb-stick.md): Der Stick installiert die Geräte, ein Skript auf dem MacBook verbindet sie und prüft das verschlüsselte Netz.

- [ ] Docker auf dem MacBook installiert, USB-Stick mit mindestens 1 GB, dazu für die Installation Bildschirm und Tastatur an den Geräten
- [ ] Image gebaut und auf den Stick geschrieben
- [ ] BIOS auf allen drei Geräten: Start nach einem Stromausfall
- [ ] Knoten 1, 2 und 3 installiert
- [ ] `swarm/usb/connect.sh` endet mit „Fertig“ (braucht das Release aus Abschnitt 2)

## 7. Antworten für `setup.sh` bereitlegen

| Frage | Antwort |
|---|---|
| Domain | `andy.kirchrath.de` |
| Anzahl der Knoten | `3` (später nicht änderbar) |
| Registry | `ghcr.io/kirchrath/` (mit Schrägstrich am Ende) |
| Version der Release-Images | `1.0.0-rc.2` (ohne `v`) |
| SMTP-Server und Port | `smtp-relay.brevo.com`, `587` |
| Absenderadresse | die in Brevo verifizierte |
| SMTP-Benutzer | „Login“ in Brevo unter *SMTP & API* |
| SMTP-Passwort | der SMTP-Schlüssel aus Abschnitt 1 |
| Andy-Konto und Betreiber-Konto | je Benutzername, E-Mail, Name und ein eigenes Passwort |

## Fertig, wenn

- [ ] `swarm/usb/connect.sh` lief ohne Fehler durch
- [ ] alle fünf Images lassen sich ohne Anmeldung ziehen
- [ ] die Antworten aus Abschnitt 7 liegen bereit

Weiter mit [online-betrieb.md](online-betrieb.md), Abschnitt 2.

## Kann warten

Google-Anbindung ([google-oauth.md](google-oauth.md)) und Überwachung mit UptimeRobot: beide erst, wenn Andy läuft.

## Quellen

- [Ollama: FAQ](https://docs.ollama.com/faq)
- [Ollama: Grafikkarten](https://docs.ollama.com/gpu)
- [AMD: ROCm für Ryzen unter Linux](https://rocm.docs.amd.com/projects/radeon-ryzen/en/latest/)
- [Ollama: Qwen 3.6](https://ollama.com/library/qwen3.6)
- [GitHub: Sichtbarkeit von Paketen](https://docs.github.com/en/packages/learn-github-packages/configuring-a-packages-access-control-and-visibility)
- [Ollama: Gemma 4](https://ollama.com/library/gemma4)
- [Brevo: SMTP](https://developers.brevo.com/docs/smtp-integration)
