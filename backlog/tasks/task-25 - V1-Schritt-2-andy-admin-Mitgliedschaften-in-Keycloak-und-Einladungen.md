---
id: TASK-25
title: 'V1 Schritt 2: andy-admin, Mitgliedschaften in Keycloak und Einladungen'
status: Done
assignee: []
created_date: '2026-12-06T14:49:20Z'
updated_date: '2026-12-07T14:42:08Z'
labels:
  - v1
dependencies:
  - TASK-4
  - TASK-24
ordinal: 25000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Neuer Service `andy-admin` mit eigenem Frontend und Betreiber-Realm; Mandanten anlegen, sperren, löschen, Export; Mandanten-Events `andy_admin_tenant`; Einladungen von Mitgliedern in Andy.

Quelle: V1.md (Reihenfolge der Umsetzung)
<!-- SECTION:DESCRIPTION:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Offen aus TASK-2: andy-platform geht in andy auf; klären, was andy-admin davon braucht (z. B. Ereignisbus zum Senden von andy_admin_tenant) und wie es das bekommt.

Aus Schritt 1c: andy veröffentlicht TenantStatusEventDto (READY, FAILED, DELETED) auf andy_tenant_status; die kafka-api.yaml von andy (GenerateOpenApiTest) fehlt noch und wird mit andy-admin gebraucht. Die Abläufe create/lock/unlock/delete stehen im TenantApplicationService bereit, der Handler für andy_admin_tenant fehlt.

Entschieden: Spring Kafka direkt (kein platform), Teilschritte a) bis h) Backend zuerst (V1.md, Vorgehen in Schritt 2), Frontend in admin-frontend/, Realm andy-admin.

Teilschritt b) erledigt: Mandanten mit Zuständen und REST in andy-admin (andy-admin/AGENTS.md). Offen: Kann der Betreiber einen Löschantrag zurücknehmen (unlock aus DELETION_REQUESTED)? Bisher nur LOCKED -> ACTIVE.

Entschieden: Der Betreiber nimmt einen Löschantrag per unlock zurück (DELETION_REQUESTED -> ACTIVE, deleteAfter entfällt).

Teilschritt c1 erledigt: kafka-api.yaml von andy (springdoc), Rückmeldung andy_tenant_status in andy-admin (Retry, andy_admin_dlt). Entschieden für c2: andy_admin_tenant als vollständiger Stand, Größengrenze im Register von andy (V1.md, Events zwischen andy-admin und andy).

Teilschritt c2 erledigt: andy-admin veröffentlicht andy_admin_tenant (vollständiger Stand), andy wendet ihn an (AdminTenantEventHandler, Version im Register). Topics und ACLs im Stack (andy_admin_tenant, andy_tenant_status, andy_andy_tenant_retry, andy_admin_tenant_status_retry, andy_admin_dlt) kommen mit Teilschritt f.

Teilschritt d) erledigt: statt Keycloak Organizations das Benutzerattribut andy_tenants mit Mapper (V1.md, Keycloak in andy-admin); erster Owner nach READY, Entfernen nach DELETED (TenantMemberships). Offen für f): Client-Secret von andy-admin als Docker Secret, Realm-Änderungen im laufenden Stack nachziehen (Import nur bei neuem Realm).

Teilschritt e) erledigt: admin-frontend/ (Liste, Anlegen, Details mit Bearbeiten und Aktionen; Realm andy-admin mit Rolle operator und Client admin-frontend; Dev-Port 5174; Produktion alles unter admin.andy.internal). Offen für f): Stack für admin.andy.internal (Traefik, Zertifikat, Realm-Import andy-admin, Image andy-admin-frontend).

Teilschritt f) erledigt: andy-admin und admin-frontend im Stack unter admin.andy.internal (swarm/andy-admin.yml, swarm/admin-frontend.yml, Traefik-Alias, /auth dort an Keycloak), Realm andy-admin per Import, frontendUrl und Nachziehen des Realms andy per swarm/keycloak/configure.sh (setup.sh), Client-Secret als Docker-Secret keycloak_andy_admin_client_secret, Kafka-Benutzer andy-admin, Betreiber-Konto per setup.sh. andy selbst noch nicht im Stack (TASK-35), SMTP für die Mail an den ersten Owner fehlt (TASK-36).

Entschieden für g): Modul member in andy, nur Server; Tabelle member (sub, E-Mail, Name, Rolle, Status INVITED/ACTIVE), Eintrag beim ersten Zugriff; GET/POST /t/{tenantId}/members, Einladen nur durch OWNER und nur als MEMBER, doppelt 409, bestehende Konten ohne Mail; eigener Client andy im Realm andy (V1.md: Mitglieder in andy). Rest der Verwaltung: TASK-37.

Teilschritt g) erledigt: Modul member in andy (andy/README.md), GET/POST /t/{tenantId}/members, Eintrag beim Zugriff, Client andy im Realm andy (configure.sh legt ihn an). Offen: TASK-37 (weitere Verwaltung), TASK-38 (Hinweis an bestehende Konten), TASK-39 (gleichzeitige Änderungen an andy_tenants); Secret von andy im Stack mit TASK-35.

Entschieden: neuer Teilschritt h) Audit mit Benutzer (createdBy/lastModifiedBy in allen Entitäten von andy und andy-admin, sub oder system, Header andy-user in Events, Spalte im lokalen Ereignis-Log, in AuditDto ohne Anzeige; V1.md: Audit mit Benutzer); Löschantrag wird i). Für i) entschieden: Ablauf der Frist per Scheduler in andy-admin (stündlich, app.tenant.deletion-check-interval) und Antrag des Owners in andy (POST /t/{id}/deletion-request, nur OWNER, 202), gemeldet als neuer Wert DELETION_REQUESTED in andy_tenant_status; andy sperrt erst mit der Rückmeldung von andy-admin.

Teilschritt h) erledigt: createdBy/lastModifiedBy an allen Entitäten von andy und andy-admin, Header andy-user, Spalte user_id im lokalen Log.

Teilschritt i) erledigt: Löschantrag des Owners (POST /t/{tenantId}/deletion-request, nur Server-Ausgabe), Annahme in andy-admin und stündliche Prüfung der Frist (TenantDeletionScheduler).

Schritt 2 abgeschlossen (Teilschritte a bis i). Der Export ist in eine eigene Aufgabe ausgelagert.
<!-- SECTION:NOTES:END -->
