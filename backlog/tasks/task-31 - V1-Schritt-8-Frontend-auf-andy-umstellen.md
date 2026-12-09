---
id: TASK-31
title: 'V1 Schritt 8: Frontend auf andy umstellen'
status: In Progress
assignee: []
created_date: '2026-12-06T14:49:23Z'
updated_date: '2026-12-09T08:37:10Z'
labels:
  - v1
dependencies:
  - TASK-30
ordinal: 31000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Das bestehende Frontend wird auf einmal auf `andy` umgestellt, wenn das Backend alle Bereiche von V0 kann: Header `X-Andy-Tenant`, Mandanten-Wechsler, neue Typen, Quellen und Ziele, Benachrichtigungen; Lebensbereiche entfallen.

Quelle: V1.md (Reihenfolge der Umsetzung)
<!-- SECTION:DESCRIPTION:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Aus TASK-5: Alle Routen des Frontends wandern unter /t/<uuid>/…; Einstieg / leitet auf den zuletzt genutzten Mandanten weiter.

Monitoring entfällt: das V1-Frontend bekommt keinen Monitoring-Eintrag (V0-Platzhalter /monitoring wird nicht übernommen).

Geändert: kein Header X-Andy-Tenant, der Mandant steht im API-Pfad /t/{tenantId}/…; Benachrichtigungen nur für den geöffneten Mandanten (/user/queue/tenants/{tenantId}/notifications).

Teil 1 (Fundament) umgesetzt: GET /tenants, API-Wrapper src/api/andy, TenantGate/TenantSwitch, Router-Basename /t/<uuid>. Bis Teil 5 nutzen die Seiten noch die V0-Backends; die E2E-Tests laufen erst mit Teil 5 wieder.

Teil 2 umgesetzt: Aufgaben, Notizen, Termine, Projekte, Schnelleingabe (nur Text und optionales Projekt, Liste per /inputs) und Graph (Knoten Vertrag/Rechnung statt Warnung) laufen über den einen Client von andy. Entfernt: Warnungen (werden in V1 zu Aufgaben), Kafka-Quelle, Lebensbereiche, V0-Seiten Einstellungen/E-Mail/KI; Einstellungen kommen mit Teil 4 zurück. Verträge und Rechnungen haben im Graph noch keine Detailseite (Teil 3). Die E2E-Tests laufen erst mit Teil 5 wieder.

Teil 3 umgesetzt: Einkauf (eine Liste, Abhaken per Klick, Text/Menge inline, Abgehakte entfernen, Live-Push), Finanzen (Reiter Verträge/Rechnungen, Details mit Kündigen/Reaktivieren bzw. Bezahlt/Stornieren/Wieder öffnen, Löschen mit Bestätigung, Rechnungen eines Vertrags), Karte Dokumente (Liste, Download, Löschen, Upload) auf beiden Detailseiten, Graph-Knoten Vertrag/Rechnung mit Link. Platzhalterseiten und das Kennzeichen 'bald' entfernt. Offen: Teil 4 (Quellen, Ziele, Einstellungen, Benachrichtigungen), Teil 5 (E2E).

Teil 4a umgesetzt: Einstellungen (/settings) mit KI (Anbieter, URL, Modell, Key, Verbindungstest) und Element-Typen, nur Owner. Offen: 4b Quellen, 4c Benachrichtigungen.

Teil 4b umgesetzt: Quellen unter /settings/sources (alle sieben Typen, Test, Verbinden per Zustimmung). Ziele (5a/5b/5d) und Benachrichtigungen folgen als 4c und 4d.

Teil 4c umgesetzt: Meldungen (Glocke im Header, Seite /notifications, Signal auf dem Mandanten-Topic). Offen: Ziele; TARGET_RECONNECT führt bis dahin nur auf /settings.

Teil 4d umgesetzt: Ziele (/settings/targets, CalDAV, Google Kalender/Aufgaben, Markdown-Git; pausieren, verbinden, testen). Teil 4 damit komplett; offen nur Teil 5 (E2E).

Teil 5 umgesetzt: E2E auf V1 umgeschrieben (andy + andy-admin, Mandant über andy-admin, KI-Einstellung per Setup-Projekt, Stub je Elementart, neue Szenarien Einkauf, Finanzen, Einstellungen, E-Mail-Quelle). Testschalter app.allow-private-hosts nur für die E2E-Umgebung. Nicht abgedeckt: Ziele, OAuth, Meldungen.
<!-- SECTION:NOTES:END -->
