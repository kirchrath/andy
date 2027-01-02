# Eigener Router für das Andy-Netz

Ein Raspberry Pi 3 trennt die Geräte von Andy vom Heimnetz. Nach außen nimmt er jede Adresse an, die der Router des Internetanschlusses vergibt. Nach einem
Anbieterwechsel steckst du nur das Kabel um, an den Andy-Geräten ändert sich nichts.

```
Internet ── Router des Anbieters ── Pi 3 ── Switch ─┬─ Knoten 1 bis 3
                Heimnetz             │              └─ KI-Server
                                     └─ WLAN „Andy-Verwaltung“ (MacBook)
```

| Von | Nach | Erlaubt |
|---|---|---|
| Andy-Netz | Internet | ja (Tunnel, Sicherung, E-Mail, Updates) |
| Andy-Netz | Heimnetz | nein, auch nicht die Oberfläche des Heimrouters |
| Heimnetz und Internet | Andy-Netz, Pi | nein. Andy selbst läuft für alle über den Cloudflare Tunnel |
| WLAN „Andy-Verwaltung“ | Andy-Netz, Internet | ja, für `https://admin.<Domain>` und SSH |

| Gerät | Adresse |
|---|---|
| Pi (Router und DNS) | `192.168.77.1` |
| Andy, gemeinsame Adresse | `192.168.77.10` |
| Knoten 1, 2, 3 | `192.168.77.11`, `.12`, `.13` |
| KI-Server | `192.168.77.20` |
| automatisch vergeben, z. B. MacBook | `192.168.77.100` bis `.199` |

**Fällt der Pi aus**, ist Andy nicht erreichbar, die Daten bleiben auf den Knoten sicher. Deshalb eine zweite SD-Karte mit demselben Image bereitlegen.

## 1. Material

- [ ] Raspberry Pi 3 Model B oder B+, stabiles Netzteil (5 V, 2,5 A), zwei SD-Karten ab 1 GB
- [ ] USB-Netzwerkadapter mit Realtek RTL8152/8153 oder ASIX AX88772/88178/88179. Andere gehen nur, wenn sie ohne eigenen Treiber auskommen (CDC)
- [ ] Switch mit mindestens 5 Anschlüssen

## 2. Image bauen

Nötig ist nur Docker. Die Adressen und der SSH-Schlüssel kommen aus `usb.env`, der Vorlage für den USB-Stick; die Adressen von oben stehen schon darin.

```bash
cp swarm/usb/usb.env.example swarm/usb/usb.env             # falls noch nicht vorhanden
cp swarm/router/router.env.example swarm/router/router.env # DOMAIN eintragen
swarm/router/build.sh
```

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

1. **USB-Adapter** an den Router des Internetanschlusses, **eingebauter Anschluss** an den Switch.
2. Pi einschalten und etwa zwei Minuten warten.
3. Das MacBook mit dem WLAN „Andy-Verwaltung“ verbinden und prüfen: Eine Internetseite öffnet sich, und `ssh root@192.168.77.1` meldet dich ohne Passwort an.
4. Jetzt erst die Geräte mit dem [USB-Stick](usb-stick.md) installieren, sie brauchen dafür Internet über den Pi.

Im WLAN „Andy-Verwaltung“ zeigt `admin.<Domain>` von selbst auf Andy, ein Eintrag in der hosts-Datei ist nicht nötig.

## Später

- **Neuer Internetanschluss:** Kabel des USB-Adapters in den neuen Router stecken. Ist Andy nach einer Minute nicht online, den Pi neu starten.
- **Ausnahme:** Vergibt der neue Router selbst Adressen mit `192.168.77.`, dort ein anderes Netz einstellen.
- **Updates:** OpenWrt aktualisiert sich nicht selbst. Zweimal im Jahr die Version in `swarm/router/build.sh` erneuern (die Prüfsumme nennt Docker Hub unter
  `openwrt/imagebuilder`, Tag `bcm27xx-bcm2710-v<Version>`), das Image bauen, auf die Ersatzkarte schreiben und die Karten tauschen.
- **Andere Einstellungen:** in `swarm/router/files/` oder den `.env`-Dateien ändern und neu bauen, nicht auf dem Pi. Sonst fehlen sie auf der Ersatzkarte.
- **Nach einem Kartentausch** meldet SSH einen geänderten Schlüssel: `ssh-keygen -R 192.168.77.1`.
