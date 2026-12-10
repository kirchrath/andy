---
id: TASK-45
title: OpenAPI der lokalen Mandanten-Endpunkte
status: Done
assignee: []
created_date: '2026-12-09T13:34:18Z'
updated_date: '2026-12-09T14:46:31Z'
labels:
  - v1
  - klärung
dependencies: []
ordinal: 45000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Die Endpunkte createTenant, renameTenant und deleteTenant (LocalTenantController, nur andy.mode=local, TASK-32 Schritt 9b) fehlen in andy/openapi.yaml, weil die Spec im Servermodus erzeugt wird. Zurückgestellt; Vorschlag: zweiter Lauf des GenerateOpenApiTest im lokalen Modus, dann Typen im Frontend generieren (Schritt 9c).
<!-- SECTION:DESCRIPTION:END -->
