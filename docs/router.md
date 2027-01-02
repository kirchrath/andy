# Eigener Router für das Andy-Netz

Ein Raspberry Pi 3 trennt die Geräte von Andy vom Heimnetz. Nach außen nimmt er jede Adresse an, die der Router des Internetanschlusses vergibt. Nach einem
Anbieterwechsel steckst du nur das Kabel um, an den Andy-Geräten ändert sich nichts.

```
Internet ── Router des Anbieters ─┬─ Pi 3 ── Switch ─┬─ Knoten 1 bis 3
                Heimnetz          │   │              └─ KI-Server
Internet ── 4G-Router (Reserve) ──┘   └─ WLAN „Andy-Verwaltung“ (MacBook)
```

| Von | Nach | Erlaubt |
|---|---|---|
| Andy-Netz | Internet | ja (Tunnel, Sicherung, E-Mail, Updates) |
| Andy-Netz | Heimnetz, Netz des 4G-Routers | nein, auch nicht die Oberfläche der beiden Router |
| Heimnetz und Internet | Andy-Netz, Pi | nein. Andy selbst läuft für alle über den Cloudflare Tunnel |
| WLAN „Andy-Verwaltung“ | Andy-Netz, Internet | ja, für `https://admin.<Domain>` und SSH |

| Gerät | Adresse |
|---|---|
| Pi (Router und DNS) | `192.168.77.1` |
| Andy, gemeinsame Adresse | `192.168.77.10` |
| Knoten 1, 2, 3 | `192.168.77.11`, `.12`, `.13` |
| KI-Server | `192.168.77.20` |
| automatisch vergeben, z. B. MacBook | `192.168.77.100` bis `.199` |

Namen löst der Pi über Cloudflare (`1.1.1.1`) und Quad9 (`9.9.9.9`) auf, nicht über die Router davor. So funktioniert das mit beiden Leitungen gleich.

**Fällt der Pi aus**, ist Andy nicht erreichbar, die Daten bleiben auf den Knoten sicher. Deshalb eine zweite SD-Karte mit demselben Image bereitlegen.

## Zweite Internetleitung (4G)

Der 4G-Router ist optional. Ein zweiter USB-Adapter verbindet ihn mit dem Pi, der alle paar Sekunden prüft, ob das Internet über die Hauptleitung
erreichbar ist. Ist es das etwa eine halbe Minute lang nicht, übernimmt 4G. Kommt die Hauptleitung wieder, schaltet der Pi von selbst zurück. Bei jedem
Wechsel brechen offene Verbindungen ab, der Tunnel baut sich danach neu auf.

Das Datenvolumen ist begrenzt, deshalb gilt während des Ausfalls:

- **Nur die drei Knoten** kommen über 4G ins Internet. Der KI-Server antwortet Andy weiter, das MacBook erreicht im WLAN nur noch die Andy-Geräte.
- **Die Sicherung nach S3** (`amazonaws.com`) und **Systemupdates** (`debian.org`, `ubuntu.com`) sind gesperrt. Das Archiv entsteht trotzdem auf dem Knoten, der
  Dienst meldet einen Fehler. Die nächste Sicherung nach dem Ausfall ist wieder vollständig, verpasste Archive werden nicht nachträglich hochgeladen.
- **Nicht gesperrt** sind Docker-Images. Also während eines Ausfalls kein `./setup.sh` mit einer neuen Version starten.

## 1. Material

- [ ] Raspberry Pi 3 Model B oder B+, stabiles Netzteil (5 V, 2,5 A), zwei SD-Karten ab 1 GB
- [ ] USB-Netzwerkadapter mit Realtek RTL8153, empfohlen **TP-Link UE300** (USB-A). Mit Rückgaberecht kaufen, Hersteller wechseln den Chip manchmal ohne neuen Namen.
  Nicht geeignet: ASIX AX88179 in allen Varianten (z. B. TP-Link UE306), dazu gibt es Berichte über Abstürze und fehlende Netzwerkkarten unter OpenWrt
- [ ] Für 4G: ein zweiter Adapter dieser Art und der 4G-Router mit einem freien Netzwerkanschluss
- [ ] Switch mit mindestens 5 Anschlüssen

## 2. Image bauen

Nötig ist nur Docker. Die Adressen und der SSH-Schlüssel kommen aus `usb.env`, der Vorlage für den USB-Stick; die Adressen von oben stehen schon darin.

```bash
cp swarm/usb/usb.env.example swarm/usb/usb.env             # falls noch nicht vorhanden
cp swarm/router/router.env.example swarm/router/router.env # DOMAIN eintragen, für 4G auch MOBILE_MAC
swarm/router/build.sh
```

`MOBILE_MAC` ist die MAC-Adresse des Adapters, der zum **4G-Router** führt. Sie steht meist auf dem Adapter. Sonst beide Adapter nacheinander ans MacBook stecken und
mit `networksetup -listallhardwareports` ablesen („Ethernet Address“). Die beiden müssen sich unterscheiden, sonst kann der Pi sie nicht auseinanderhalten.
Den 4G-Adapter danach beschriften.

Das Skript denkt sich das WLAN-Passwort aus und trägt es in `router.env` ein. Übernimm es in deinen Passwort-Manager. Ergebnis:
`swarm/router/build/andy-router.img.gz`. Datei und SD-Karte enthalten das WLAN-Passwort, also nicht weitergeben.

## 3. SD-Karte beschreiben (Mac)

Alles auf der Karte geht verloren. Mit beiden Karten wiederholen.

```bash
diskutil list external                     # Karte finden, z. B. /dev/disk4. Größe vergleichen!
diskutil unmountDisk /dev/disk4
gzip -dc swarm/router/build/andy-router.img.gz | sudo dd of=/dev/rdisk4 bs=4m
diskutil eject /dev/disk4
```

`gzip` meldet dabei „trailing garbage ignored“. Das ist normal, OpenWrt hängt eigene Angaben an.

## 4. Anschließen

1. **USB-Adapter** an den Router des Internetanschlusses, **eingebauter Anschluss** an den Switch. Für 4G den beschrifteten Adapter an den 4G-Router.
2. Pi einschalten und etwa zwei Minuten warten.
3. Das MacBook mit dem WLAN „Andy-Verwaltung“ verbinden und prüfen: Eine Internetseite öffnet sich, und `ssh root@192.168.77.1` meldet dich ohne Passwort an.
4. Nur mit 4G: `ssh root@192.168.77.1 'ip -4 addr show wan0; ip -4 addr show mobile0'` muss bei **beiden** eine Adresse zeigen, und zwar von dem jeweils richtigen
   Router. Fehlt `mobile0`, stimmt `MOBILE_MAC` nicht. Dann könnte 4G unbemerkt die Hauptleitung sein, ohne jede Sperre.
5. Kaltstart prüfen: den Pi dreimal ganz vom Strom trennen. Jedes Mal muss nach zwei Minuten wieder Internet da sein.
6. Jetzt erst die Geräte mit dem [USB-Stick](usb-stick.md) installieren, sie brauchen dafür Internet über den Pi.

Im WLAN „Andy-Verwaltung“ zeigt `admin.<Domain>` von selbst auf Andy, ein Eintrag in der hosts-Datei ist nicht nötig.

## 5. Umschaltung prüfen (4G)

Sobald Andy online ist, einmal am Hauptrouter die **Internetleitung** ziehen, nicht das Kabel zum Pi. Nach etwa einer Minute muss Andy wieder erreichbar sein.
`ssh root@192.168.77.1 'logread | grep andy-uplink'` zeigt jeden Wechsel. Danach die Leitung wieder einstecken und die Rückkehr abwarten. Diese Probe alle paar
Monate wiederholen, sonst fällt eine abgelaufene SIM-Karte erst im Ernstfall auf.

## Später

- **Kein Internet nach dem Einschalten:** Der UE300 startet manchmal als CD-Laufwerk. Der Pi schaltet ihn von selbst um, `logread | grep andy-adapters` zeigt es. Steht
  dort alle zehn Sekunden eine neue Zeile, gelingt es nicht: Adapter kurz abziehen, sonst tauschen.

- **Neuer Internetanschluss:** Kabel des USB-Adapters in den neuen Router stecken. Ist Andy nach einer Minute nicht online, den Pi neu starten.
- **Ausnahme:** Vergibt der neue Router selbst Adressen mit `192.168.77.`, dort ein anderes Netz einstellen.
- **Updates:** OpenWrt aktualisiert sich nicht selbst. Zweimal im Jahr die Version in `swarm/router/build.sh` erneuern (die Prüfsumme nennt Docker Hub unter
  `openwrt/imagebuilder`, Tag `bcm27xx-bcm2710-v<Version>`), das Image bauen, auf die Ersatzkarte schreiben und die Karten tauschen.
- **Andere Einstellungen:** in `swarm/router/files/` oder den `.env`-Dateien ändern und neu bauen, nicht auf dem Pi. Sonst fehlen sie auf der Ersatzkarte.
- **Nach einem Kartentausch** meldet SSH einen geänderten Schlüssel: `ssh-keygen -R 192.168.77.1`.
