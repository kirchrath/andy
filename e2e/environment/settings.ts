import { fileURLToPath } from 'node:url';

/** Test values of the end-to-end environment (docker-compose.yml); none of them is a secret. */
export const BASE_URL = 'http://localhost:7180';
export const REALM = 'andy';
export const CLIENT_ID = 'andy-frontend';
export const KEYCLOAK_ADMIN = { username: 'admin', password: 'admin-e2e' } as const;
export const TEST_USER = { username: 'e2e', password: 'e2e-password', firstName: 'Erika', lastName: 'Test' } as const;
export const FRONTEND_IMAGE = 'andy-frontend:e2e';
export const ANDY_CORE_IMAGE = 'andy-core:e2e';
export const ANDY_TASK_IMAGE = 'andy-task:e2e';
export const ANDY_INVOICE_IMAGE = 'andy-invoice:e2e';
export const ANDY_CONTRACT_IMAGE = 'andy-contract:e2e';
export const ANDY_SHOPPING_IMAGE = 'andy-shopping:e2e';
export const ANDY_ALERT_IMAGE = 'andy-alert:e2e';
export const ANDY_NOTE_IMAGE = 'andy-note:e2e';
export const ANDY_APPOINTMENT_IMAGE = 'andy-appointment:e2e';
export const ANDY_PROJECT_IMAGE = 'andy-project:e2e';
export const ANDY_MAIL_IMAGE = 'andy-mail:e2e';
export const ANDY_KAFKA_IMAGE = 'andy-kafka:e2e';
export const ANDY_GRAPH_IMAGE = 'andy-graph:e2e';
export const ANDY_ASK_IMAGE = 'andy-ask:e2e';
/** SMTP port of the test mail server (GreenMail), published for the tests; andy-mail reads its mailbox via IMAP. */
export const SMTP_PORT = 7125;
export const MAIL_ADDRESS = 'andy@andy.test';

/** Directory that andy-mail reads Outlook emails from (mounted into its container); the tests write files here. */
export const OUTLOOK_INBOX = fileURLToPath(new URL('../inbox/', import.meta.url));
