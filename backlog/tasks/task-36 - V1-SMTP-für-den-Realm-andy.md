---
id: TASK-36
title: 'V1: SMTP für den Realm andy'
status: Done
assignee: []
created_date: '2026-12-07T11:55:28Z'
updated_date: '2026-12-12T03:16:13Z'
labels:
  - v1
  - klärung
dependencies: []
ordinal: 36000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
andy-admin legt den ersten Owner eines Mandanten in Keycloak an und schickt ihm per executeActionsEmail die Mail zum Setzen des Passworts (siehe andy-admin/AGENTS.md). Der Realm andy hat im Stack noch keinen SMTP-Server; die Mail geht daher nicht raus. Offen: welcher SMTP-Server, wie die Zugangsdaten in setup.sh und configure.sh kommen.
<!-- SECTION:DESCRIPTION:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Umgesetzt (ungeprüft gegen einen echten SMTP-Server): setup.sh fragt SMTP ab, Docker-Secret smtp_password, configure.sh setzt smtpServer im Realm andy; Dokumentation in swarm/AGENTS.md. Dienst: Transaktionsdienst (Brevo/Mailgun).
<!-- SECTION:NOTES:END -->
