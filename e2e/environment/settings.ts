/** Test values of the end-to-end environment (docker-compose.yml); none of them is a secret. */
export const BASE_URL = 'http://localhost:7180';
export const REALM = 'andy';
export const ADMIN_REALM = 'andy-admin';
export const CLIENT_ID = 'andy-frontend';
export const ADMIN_CLIENT_ID = 'admin-frontend';
export const KEYCLOAK_ADMIN = { username: 'admin', password: 'admin-e2e' } as const;
export const TEST_USER = { username: 'e2e', password: 'e2e-password', firstName: 'Erika', lastName: 'Test' } as const;
export const TEST_USER_EMAIL = 'e2e@example.test';
export const OPERATOR = { username: 'operator', password: 'operator-e2e' } as const;
/** The secret of the service account clients andy and andy-admin in realm andy (docker-compose.yml). */
export const SERVICE_SECRET = 'e2e-service-secret';
export const TENANT_NAME = 'E2E';
export const FRONTEND_IMAGE = 'andy-frontend:e2e';
export const ANDY_IMAGE = 'andy:e2e';
export const ANDY_ADMIN_IMAGE = 'andy-admin:e2e';
/** SMTP port of the test mail server (GreenMail), published for the tests; andy reads its mailbox via IMAP. */
export const SMTP_PORT = 7125;
export const MAIL_ADDRESS = 'andy@andy.test';
/** Where global setup stores the ID of the test tenant for the tests (in the environment of the worker processes). */
export const TENANT_FILE = new URL('../.tenant', import.meta.url);
