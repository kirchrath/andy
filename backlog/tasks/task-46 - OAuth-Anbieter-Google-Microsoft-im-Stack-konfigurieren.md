---
id: TASK-46
title: OAuth-Anbieter (Google, Microsoft) im Stack konfigurieren
status: To Do
assignee: []
created_date: '2026-12-09T16:49:27Z'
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
