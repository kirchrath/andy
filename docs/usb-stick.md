# Geräte mit dem USB-Stick einrichten

Ein USB-Stick macht aus einem leeren Gerät einen fertigen Knoten für Andy. Ein Skript auf deinem Rechner verbindet danach die drei Geräte. Gebaut wird
beides auf dem Mac (auch Apple Silicon) oder unter Linux, nötig ist nur Docker.

> [!WARNING]
> Der Stick **löscht das interne Laufwerk** des Geräts, das damit startet. Er fragt vorher einmal nach.

| Der Stick erledigt | Das Skript `connect.sh` erledigt | Bleibt von Hand |
|---|---|---|
| Debian, feste IP-Adresse, Name `andy-1` bis `andy-3` | Docker Swarm mit den Knotennummern | BIOS |
| Docker und alle Werkzeuge | Test des verschlüsselten Netzes | Auswahl des Knotens und Bestätigung |
| Benutzer `andy`, Anmeldung nur mit deinem SSH-Schlüssel | Repository in `/opt/andy` | `./setup.sh` (zeigt Passwörter nur einmal) |
| Firewall, Zeitzone, Uhrzeit, kein Ruhezustand | keepalived mit gemeinsamem Passwort | `sudo aws configure` |
| tägliche Sicherheitsupdates von Debian | Vorbereitung der Sicherung | Neustart nach einem neuen Kernel |

Auf dem Stick liegen keine Passwörter und kein privater Schlüssel, aber eure IP-Adressen und dein öffentlicher Schlüssel.

## 1. Einstellungen

```bash
cp swarm/usb/usb.env.example swarm/usb/usb.env
```

Die Adressen in `usb.env` passen zum [Router für das Andy-Netz](router.md), dein Rechner muss in dessen WLAN sein. Mit einem anderen Router alle anpassen. Die Datei wird nicht eingecheckt. Fehlt noch ein SSH-Schlüssel:
`ssh-keygen -t ed25519`. Ohne den privaten Schlüssel kommt niemand mehr auf die Geräte, also sichern.

## 2. Image bauen

```bash
swarm/usb/build.sh
```

Beim ersten Mal lädt es den Debian-Installer (etwa 800 MB) und prüft ihn. Ergebnis: `swarm/usb/build/andy-usb.iso`.

## 3. Stick beschreiben (Mac)

Der Stick braucht mindestens 1 GB, alles darauf geht verloren.

```bash
diskutil list external                     # Stick finden, z. B. /dev/disk4. Größe vergleichen!
diskutil unmountDisk /dev/disk4
sudo dd if=swarm/usb/build/andy-usb.iso of=/dev/rdisk4 bs=4m
diskutil eject /dev/disk4
```

Danach meldet macOS vielleicht, dass der Datenträger nicht lesbar ist. Das ist normal, „Auswerfen“ wählen.

## 4. Jedes Gerät installieren

Nötig sind Netzwerkkabel mit Internet und für diesen Schritt Bildschirm und Tastatur.

1. Im BIOS einmalig einstellen: nach einem Stromausfall selbst einschalten, Start im UEFI-Modus.
2. Mit dem Stick starten (beim HP EliteDesk die Taste F9 für das Startmenü) und im Menü die Nummer des Knotens wählen.
3. Prüfen, ob Name und Laufwerk stimmen, dann mit „Ja“ bestätigen. Gibt es nicht genau ein internes Laufwerk, bricht der Stick ab, ohne etwas zu ändern.
4. Warten, bis sich das Gerät **selbst ausschaltet**. Stick abziehen, einschalten. Der Stick kann sofort ins nächste Gerät.
   Meldet es vorher „Der letzte Schritt ist fehlgeschlagen“, fehlt meist das Internet: Kabel prüfen, „Weiter“ versucht es noch einmal.

## 5. Geräte verbinden

```bash
ssh-add ~/.ssh/id_ed25519     # nur wenn der Schlüssel eine Passphrase hat
swarm/usb/connect.sh
```

Das Release aus `usb.env` muss als Tag auf GitHub liegen. Das Skript lässt sich jederzeit erneut starten, am Ende zeigt es den Befehl für `./setup.sh`.
Meldet es einen Fehler beim verschlüsselten Netz, sperrt etwas zwischen den Geräten UDP 4789 oder das IP-Protokoll 50.

## Später

- **Ersatzgerät:** mit demselben Stick und derselben Nummer installieren, dann `ssh-keygen -R <IP>` auf dem Mac. Weiter mit
  [Defektes Gerät ersetzen](../swarm/AGENTS.md#defektes-gerät-ersetzen).
- **Neuer Kernel:** `cat /var/run/reboot-required` zeigt, ob ein Neustart fällig ist. Immer nur **ein** Gerät neu starten und warten, bis es wieder da ist.
- **Docker** aktualisiert sich nicht selbst: `sudo apt update && sudo apt upgrade`, auch das ein Gerät nach dem anderen.
- **Kein Zugang mehr per SSH:** Mit dem Stick starten und „Rettungsmodus“ wählen. Eine Anmeldung mit Passwort am Gerät gibt es nicht.
