# Auftragsverarbeitung: technische und organisatorische Maßnahmen (Entwurf)

> Entwurf, keine Rechtsberatung; der Vertrag selbst (Gegenstand, Dauer, Weisungen, Unterauftragnehmer) ist rechtlich zu erstellen.

| Maßnahme | Umsetzung |
|---|---|
| Trennung der Mandanten | eigenes Schema `t_<uuid>` je Mandant; Zugriff nur über den Mandantenkontext (`TenantContext`), ArchUnit prüft die Module |
| Zugriffskontrolle | Anmeldung über Keycloak (Realm `andy`), Mitgliedschaft und Rolle (Owner/Mitglied) im Token, Prüfung bei jeder Anfrage |
| Verschlüsselung der Zugangsdaten | Datenschlüssel je Mandant, mit dem Hauptschlüssel umhüllt (Rotation und Sicherung: TASK-41 offen) |
| Transport | TLS über Traefik (eigene CA im Heimnetz bzw. öffentliche Zertifikate je Betrieb); Kafka mit SASL/SCRAM und ACL |
| Protokollierung | Audit mit Benutzer an allen Entitäten; Logs ohne Inhalte |
| Löschkonzept | Löschantrag, Frist, endgültiges Löschen; Topics und Sicherungen laufen aus (siehe Datenschutzerklärung) |
| Sicherung | tägliche Sicherung der Datenbank; Wiederherstellung je Mandant, regelmäßig zu testen |
| Auskunft und Export | Export eines Mandanten (TASK-40 offen) |
| Support-Zugriff | nur mit Freigabe des Mandanten, Audit-Log |
