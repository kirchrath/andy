---
id: TASK-46
title: OAuth-App je Mandant statt Stack-Konfiguration
status: Done
assignee: []
created_date: '2026-12-09T16:49:27Z'
updated_date: '2026-12-09T17:48:07Z'
labels:
  - v1
  - klärung
dependencies: []
ordinal: 46000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
andy.yml setzt keine app.oauth.providers.<name>.client-id/client-secret; ohne sie sind OAuth-Ziele und -Quellen im Stack nicht nutzbar. Secrets (configtree) und setup.sh-Abfrage ergänzen; Redirect-URL https://andy.internal/api/andy/oauth/callback bei den Anbietern eintragen.
<!-- SECTION:DESCRIPTION:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Entscheidung: Jeder Mandant hinterlegt seine eigene OAuth-App (nur Owner, Tabelle im Mandanten-Schema, Secret mit Mandantenschlüssel verschlüsselt); app.oauth.providers entfällt komplett (lokale Ausgabe und E2E-Stub werden umgestellt). Nur Google jetzt, Microsoft mit 5c.

Umgesetzt: Modul oauthapp (Tabelle oauth_application, V36, /t/{id}/settings/oauth, nur Owner, nur Google), OAuthGateway liest die App des Mandanten über OAuthApplications, app.oauth.providers hält nur noch Adressen; Frontend-Tab OAuth-App; E2E legt die App an. Nur Google, Microsoft mit 5c.
<!-- SECTION:NOTES:END -->
