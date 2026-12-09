# Datenschutzerklärung (Entwurf)

> Entwurf, keine Rechtsberatung; siehe [README](README.md).

**Verantwortlicher / Auftragsverarbeiter:** `<Name und Anschrift des Betreibers>`. Der Betreiber verarbeitet die Daten eines
Mandanten in dessen Auftrag (Auftragsverarbeitungsvertrag, siehe [avv-tom.md](avv-tom.md)).

## Welche Daten verarbeitet Andy

- Konto: Benutzername, E-Mail-Adresse, Rolle im Mandanten (Keycloak, Realm `andy`).
- Eingaben und Elemente: Aufgaben, Termine, Notizen, Einkauf, Verträge, Rechnungen, Projekte, Tags samt Dokumenten (PDF).
- Quellen: E-Mails (IMAP, Gmail, Microsoft), Kalender, Aufgaben und Notizen (CalDAV, Google, Microsoft 365), Markdown in Git.
- Zugangsdaten der Quellen, Ziele und KI-Anbieter: verschlüsselt je Mandant (Datenschlüssel, mit dem Hauptschlüssel des Betreibers
  umhüllt), nie im Klartext angezeigt oder protokolliert.
- Protokolle ohne Inhalte (nur IDs und Mandant); Audit mit Benutzer (`createdBy`, `lastModifiedBy`).

## KI-Anbieter

Der Mandant wählt seinen KI-Anbieter (Ollama, Anthropic, OpenAI-kompatibel) selbst und schließt die Verträge selbst. Eingaben
(z. B. E-Mail- und Notizinhalte) gehen zur Analyse an diesen Anbieter. Andy leitet nur weiter und speichert keine Antworten außer
den angelegten Elementen.

## Speicherdauer und Löschung

- Löschantrag eines Owners: Sperre, Frist (`<n Tage>`), dann endgültiges Löschen von Schema, Schlüssel und Realm-Zuordnung.
- **Kafka:** Inhalte gelöschter Mandanten bleiben höchstens so lange in den Topics (einschließlich Retry- und Dead-Letter-Topics),
  wie deren Aufbewahrung dauert: `<Aufbewahrung der Topics>`.
- **Sicherungen:** tägliche Sicherung des Datenbankservers; gelöschte Mandanten verschwinden mit der Aufbewahrungsfrist der
  Sicherungen (`<z. B. 30 Tage>`).
- Dokumente zu Eingaben, die nicht übernommen werden, löscht ein Zeitplan nach 14 Tagen (konfigurierbar).

## Unterauftragsverarbeiter

`<Hosting>`, `<Sicherung>`, `<E-Mail-Versand für Einladungen (SMTP des Realms)>`. Weitere nur nach Information der Mandanten.

## Rechte der Betroffenen

Auskunft, Berichtigung, Löschung, Einschränkung, Datenübertragbarkeit (Export eines Mandanten, TASK-40 noch offen), Widerspruch,
Beschwerde bei der Aufsichtsbehörde. Kontakt: `<Adresse>`.
