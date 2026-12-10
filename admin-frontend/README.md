# admin-frontend

Oberfläche des Betreibers: Mandanten anlegen, bearbeiten, sperren, entsperren und löschen (über `andy-admin`).
Regeln: [AGENTS.md](AGENTS.md).

```bash
cd admin-frontend
npm ci && npm run lint && npm run coverage && npm run build
npm run dev            # http://localhost:5174 (Keycloak 7080, andy-admin 7092)
npm run generate:api   # src/api/andy-admin/schema.d.ts aus ../andy-admin/openapi.yaml
```

Anmelden kann sich lokal ein Konto des Realms `andy-admin` mit der Realm-Rolle `operator` (in der Keycloak-Admin-Konsole
anlegen). Image: `./build.sh admin-frontend` → `andy-admin-frontend:<version>`.
