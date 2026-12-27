---
id: TASK-56.4
title: Traefik, Zertifikate und Keycloak auf drei Knoten
status: To Do
assignee: []
created_date: '2026-12-27T14:39:28Z'
updated_date: '2026-12-27T15:46:33Z'
labels:
  - v1
dependencies: []
parent_task_id: TASK-56
ordinal: 61000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Traefik auf allen Knoten mit einem Zertifikat aus step-ca (1 Jahr, versioniertes Docker-Secret), Root-Zertifikat als Docker-Config statt über das Volume von step-ca. Keycloak und cloudflared mehrfach. Gemeinsame Adresse im Heimnetz per keepalived.
<!-- SECTION:DESCRIPTION:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Keycloak: db-pool-max-size ausdrücklich setzen (Standard 100 je Instanz) und gegen max_connections von PostgreSQL prüfen. Traefik braucht das Wurzelzertifikat noch aus dem Volume von step-ca.
<!-- SECTION:NOTES:END -->
