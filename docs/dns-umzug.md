# DNS-Umzug von `kirchrath.de` zu Cloudflare: Checkliste

Die DNS-Zone von `kirchrath.de` zieht von deSEC zu Cloudflare um, damit Andy über den Cloudflare Tunnel unter `andy.kirchrath.de` erreichbar
wird. Registrar bleibt domainprovider.de. Die Schritte 1–6 gehen ohne den Server; Schritt 7 kommt erst beim Deployment
([online-betrieb.md](online-betrieb.md)).

> [!WARNING]
> Die Reihenfolge ist wichtig: Erst den DS-Eintrag (DNSSEC) entfernen und **warten**, dann die Nameserver wechseln. Sonst ist die Domain samt
> E-Mail für viele Nutzer nicht erreichbar (`SERVFAIL`).

Abhaken: `[ ]` durch `[x]` ersetzen. Keine Tokens oder Passwörter eintragen, das Repository ist öffentlich.

## 1. Bestand sichern

- [ ] Zugänge bereit: domainprovider.de, deSEC, Cloudflare (Zwei-Faktor-Anmeldung einschalten)
- [ ] Zone bei deSEC exportieren und außerhalb des Repositorys aufbewahren (API-Token in der deSEC-Oberfläche anlegen):

  ```bash
  curl -sf https://desec.io/api/v1/domains/kirchrath.de/zonefile/ -H "Authorization: Token $DESEC_TOKEN" > kirchrath.de.zone
  ```

- [ ] Prüfen, was an der Domain hängt: E-Mail, Webseiten, weitere Subdomains, dynamisches DNS (dedyn), Zertifikate per DNS-Challenge.
  Dienste, die Einträge über die deSEC-API ändern, müssen auf Cloudflare umgestellt werden
- [ ] Aktuellen DS-Eintrag und seine TTL notieren: `dig DS kirchrath.de +noall +answer`

## 2. Zone bei Cloudflare anlegen

- [ ] `kirchrath.de` hinzufügen (Free-Tarif); die zwei zugewiesenen Nameserver notieren
- [ ] Zonendatei importieren (DNS, Records, Import) oder die Einträge von Hand übernehmen
- [ ] Jeden Eintrag mit der Zonendatei vergleichen. **Nicht** übernehmen: `SOA`, `NS` der Domain selbst, `DNSKEY`, `CDS`, `CDNSKEY`, `RRSIG`, `NSEC*`
- [ ] Bestehende `A`-, `AAAA`- und `CNAME`-Einträge auf **DNS only** (graue Wolke) stellen
- [ ] Für `andy` und `admin.andy` **keinen** Eintrag anlegen: `andy` legt der Tunnel an, `admin.andy` bleibt im Heimnetz

| Typ | Name | Übernommen und verglichen |
|---|---|---|
| `MX` | `kirchrath.de` | |
| `TXT` (SPF) | `kirchrath.de` | |
| `TXT`/`CNAME` (DKIM) | `<selector>._domainkey` | |
| `TXT` (DMARC) | `_dmarc` | |
| `CNAME`/`SRV` (E-Mail-Programme) | z. B. `autoconfig`, `autodiscover` | |
| `A`/`AAAA`/`CNAME` | Webseite, `www`, weitere | |
| `CAA` | `kirchrath.de` | |

- [ ] Die neuen Nameserver direkt fragen und mit den alten vergleichen, je Eintrag aus der Tabelle:

  ```bash
  dig @<cloudflare-nameserver> kirchrath.de MX +short
  dig @ns1.desec.io kirchrath.de MX +short
  ```

## 3. DNSSEC abschalten

- [ ] DS-Eintrag bei **domainprovider.de** entfernen (nicht bei deSEC; dort bleibt die Zone signiert, das schadet nicht)
- [ ] Prüfen, dass er weg ist: `dig DS kirchrath.de +short` liefert nichts
- [ ] Danach mindestens die notierte TTL abwarten, besser das 1,5-Fache; im Zweifel 48 Stunden

  DS entfernt am: ______ · Nameserver-Wechsel frühestens am: ______

## 4. Nameserver umstellen

- [ ] Bei domainprovider.de **beide** Nameserver von Cloudflare eintragen und die von deSEC entfernen
- [ ] Prüfen: `dig NS kirchrath.de +short` zeigt nur noch Cloudflare
- [ ] In Cloudflare steht die Domain auf **Active** (kann bis zu 24 Stunden dauern)

## 5. Kontrolle

- [ ] E-Mail empfangen (von einem fremden Anbieter aus schicken)
- [ ] E-Mail senden; beim Empfänger stehen SPF, DKIM und DMARC auf `pass`
- [ ] Webseiten und weitere Subdomains erreichbar, auch aus dem Mobilfunknetz
- [ ] Zone bei deSEC mindestens eine Woche stehen lassen, erst danach löschen
- [ ] Optional: DNSSEC bei Cloudflare einschalten und den **neuen** DS-Eintrag bei domainprovider.de hinterlegen

## 6. Brevo (E-Mails von Keycloak)

- [ ] `kirchrath.de` in Brevo als Absender-Domain anlegen
- [ ] Die Einträge genau so übernehmen, wie Brevo sie anzeigt; `CNAME`s auf **DNS only**
- [ ] Bestehende Einträge nicht verdoppeln: je Name nur **ein** SPF- und **ein** DMARC-Eintrag
- [ ] Domain in Brevo als verifiziert bestätigt; Absender festgelegt (z. B. `andy@kirchrath.de`)

## 7. Tunnel (beim Deployment, als letzter Schritt)

- [ ] Anmeldung und Sperrregeln funktionieren im Heimnetz
- [ ] Tunnel anlegen, öffentlicher Hostname `andy.kirchrath.de`, Dienst `https://traefik:443`, „No TLS Verify“. Cloudflare legt den `CNAME` selbst
  an; gibt es für `andy` schon einen Eintrag, schlägt das Speichern fehl
- [ ] `admin.andy.kirchrath.de` **nicht** veröffentlichen, der Name gilt nur im WLAN des [Pi](router.md) oder als hosts-Eintrag auf den Geräten des Betreibers
- [ ] Weiter mit den Prüfungen von außen in [online-betrieb.md](online-betrieb.md), Abschnitt 2

## Wenn etwas schiefgeht

- **Einzelner Dienst gestört:** Eintrag bei Cloudflare mit der Zonendatei vergleichen und auf „DNS only“ prüfen. Kein Rückbau nötig.
- **`SERVFAIL`:** Meist ist noch ein alter DS-Eintrag vorhanden oder zwischengespeichert. `dig DS kirchrath.de` prüfen, bei domainprovider.de entfernen,
  TTL abwarten.
- **Ganz zurück:** Bei domainprovider.de wieder die Nameserver von deSEC eintragen. Den DS-Eintrag von deSEC erst wieder setzen, wenn der Wechsel
  überall angekommen ist. War bei Cloudflare DNSSEC schon aktiv, vorher dessen DS-Eintrag entfernen und die TTL abwarten.

## Quellen

- [Cloudflare: DNSSEC](https://developers.cloudflare.com/dns/dnssec/) und
  [Zone bleibt auf „Pending“](https://developers.cloudflare.com/dns/zone-setups/troubleshooting/pending-nameservers/)
- [Cloudflare: Fehler beim Tunnel](https://developers.cloudflare.com/cloudflare-one/troubleshooting/tunnel/)
- [deSEC: Domains und Zonen-Export](https://desec.readthedocs.io/en/latest/dns/domains.html)
