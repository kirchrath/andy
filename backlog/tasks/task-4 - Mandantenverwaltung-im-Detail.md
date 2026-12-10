---
id: TASK-4
title: Mandantenverwaltung im Detail
status: Done
assignee: []
created_date: '2026-12-06T14:26:20Z'
updated_date: '2026-12-06T15:07:21Z'
labels:
  - v1
  - klärung
dependencies: []
ordinal: 4000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Port, Pfad und Erreichbarkeit von `andy-admin` (nur intern?); Rückmeldung von `andy` an `andy-admin` (Schema angelegt/gelöscht); Wechsel des Owners; Austritt eines Mitglieds (was mit seinen Quellen, Zielen und übertragenen Elementen geschieht); Entsperren innerhalb der Frist; wer den Export auslöst.

Quelle: V1.md
<!-- SECTION:DESCRIPTION:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Aus TASK-34: was mit den Daten eines Benutzers (Konten, Tokens, Benachrichtigungen im Mandantenschema) geschieht, wenn er den Mandanten verlässt oder sein Konto gelöscht wird; Tokens beim Anbieter widerrufen?
<!-- SECTION:NOTES:END -->

## Final Summary

<!-- SECTION:FINAL_SUMMARY:BEGIN -->
Entschieden (siehe V1.md): andy 7091 (/api/andy), andy-admin 7092 (/api/andy-admin) unter eigener interner Adresse; Rückmeldung per andy_tenant_status; mehrere Owner; Owner beantragt Löschung, nur Betreiber entsperrt; Export durch Owner (auch in der Sperrfrist); Austritt: Konten löschen, Tokens widerrufen, Elemente bleiben; gelöschtes Keycloak-Konto wie Austritt überall.
<!-- SECTION:FINAL_SUMMARY:END -->
