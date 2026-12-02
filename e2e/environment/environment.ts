import { execFileSync } from 'node:child_process';
import { basename } from 'node:path';
import { fileURLToPath } from 'node:url';

import {
  BASE_URL,
  CLIENT_ID,
  FRONTEND_IMAGE,
  KEYCLOAK_ADMIN,
  ANDY_CONTRACT_IMAGE,
  ANDY_SHOPPING_IMAGE,
  ANDY_CORE_IMAGE,
  ANDY_ALERT_IMAGE,
  ANDY_APPOINTMENT_IMAGE,
  ANDY_ASK_IMAGE,
  ANDY_GRAPH_IMAGE,
  ANDY_INVOICE_IMAGE,
  ANDY_KAFKA_IMAGE,
  ANDY_MAIL_IMAGE,
  ANDY_NOTE_IMAGE,
  ANDY_PROJECT_IMAGE,
  ANDY_TASK_IMAGE,
  REALM,
  TEST_USER,
} from './settings.ts';

const E2E_DIR = fileURLToPath(new URL('..', import.meta.url));
const FRONTEND_DIR = fileURLToPath(new URL('../../frontend', import.meta.url));
const REPOSITORY_DIR = fileURLToPath(new URL('../..', import.meta.url));
const ANDY_CORE_DIR = fileURLToPath(new URL('../../andy-core', import.meta.url));
const BACKENDS = [
  { dir: fileURLToPath(new URL('../../andy-task', import.meta.url)), image: ANDY_TASK_IMAGE },
  { dir: fileURLToPath(new URL('../../andy-alert', import.meta.url)), image: ANDY_ALERT_IMAGE },
  { dir: fileURLToPath(new URL('../../andy-note', import.meta.url)), image: ANDY_NOTE_IMAGE },
  { dir: fileURLToPath(new URL('../../andy-appointment', import.meta.url)), image: ANDY_APPOINTMENT_IMAGE },
  { dir: fileURLToPath(new URL('../../andy-project', import.meta.url)), image: ANDY_PROJECT_IMAGE },
  { dir: fileURLToPath(new URL('../../andy-mail', import.meta.url)), image: ANDY_MAIL_IMAGE },
  { dir: fileURLToPath(new URL('../../andy-kafka', import.meta.url)), image: ANDY_KAFKA_IMAGE },
  { dir: fileURLToPath(new URL('../../andy-graph', import.meta.url)), image: ANDY_GRAPH_IMAGE },
  { dir: fileURLToPath(new URL('../../andy-ask', import.meta.url)), image: ANDY_ASK_IMAGE },
  { dir: fileURLToPath(new URL('../../andy-invoice', import.meta.url)), image: ANDY_INVOICE_IMAGE },
  { dir: fileURLToPath(new URL('../../andy-contract', import.meta.url)), image: ANDY_CONTRACT_IMAGE },
  { dir: fileURLToPath(new URL('../../andy-shopping', import.meta.url)), image: ANDY_SHOPPING_IMAGE },
];
const READY_TIMEOUT_MS = 5 * 60 * 1000;
const POLL_INTERVAL_MS = 2000;

function run(command: string, args: string[], cwd: string): void {
  execFileSync(command, args, { cwd, stdio: 'inherit' });
}

/** Builds the images under test; skipped with E2E_SKIP_BUILD=true when they were built before. */
export function buildImages(): void {
  if (process.env['E2E_SKIP_BUILD'] === 'true') {
    return;
  }
  run(
    'docker',
    ['build', '--platform', 'linux/amd64', '--build-arg', 'MODE=e2e', '-t', FRONTEND_IMAGE, '.'],
    FRONTEND_DIR,
  );
  for (const { dir, image } of [{ dir: ANDY_CORE_DIR, image: ANDY_CORE_IMAGE }, ...BACKENDS]) {
    // One Maven wrapper in the repository root builds a service and the modules it needs.
    run(
      './mvnw',
      ['-B', '-q', '-pl', basename(dir), '-am', 'package', 'jib:dockerBuild', '-DskipTests', `-Djib.to.image=${image}`],
      REPOSITORY_DIR,
    );
  }
}

export function startEnvironment(): void {
  run('docker', ['compose', 'up', '-d'], E2E_DIR);
}

export function stopEnvironment(): void {
  run('docker', ['compose', 'down', '--volumes'], E2E_DIR);
}

async function isReady(url: string, expectedText?: string): Promise<boolean> {
  try {
    const response = await fetch(url);
    return response.ok && (expectedText === undefined || (await response.text()).includes(expectedText));
  } catch {
    return false;
  }
}

export async function waitUntilReady(): Promise<void> {
  const checks = [
    () => isReady(`${BASE_URL}/auth/realms/${REALM}/.well-known/openid-configuration`),
    () => isReady(`${BASE_URL}/api/andy-core/actuator/health`, '"UP"'),
    () => isReady(`${BASE_URL}/api/andy-task/actuator/health`, '"UP"'),
    () => isReady(`${BASE_URL}/api/andy-alert/actuator/health`, '"UP"'),
    () => isReady(`${BASE_URL}/api/andy-note/actuator/health`, '"UP"'),
    () => isReady(`${BASE_URL}/api/andy-appointment/actuator/health`, '"UP"'),
    () => isReady(`${BASE_URL}/api/andy-project/actuator/health`, '"UP"'),
    () => isReady(`${BASE_URL}/api/andy-mail/actuator/health`, '"UP"'),
    () => isReady(`${BASE_URL}/api/andy-kafka/actuator/health`, '"UP"'),
    () => isReady(`${BASE_URL}/api/andy-graph/actuator/health`, '"UP"'),
    () => isReady(`${BASE_URL}/api/andy-ask/actuator/health`, '"UP"'),
    () => isReady(`${BASE_URL}/api/andy-invoice/actuator/health`, '"UP"'),
    () => isReady(`${BASE_URL}/api/andy-contract/actuator/health`, '"UP"'),
    () => isReady(`${BASE_URL}/api/andy-shopping/actuator/health`, '"UP"'),
    () => isReady(`${BASE_URL}/`),
  ];
  const deadline = Date.now() + READY_TIMEOUT_MS;
  for (const check of checks) {
    while (!(await check())) {
      if (Date.now() > deadline) {
        throw new Error('The end-to-end environment did not become ready in time');
      }
      await new Promise((resolve) => setTimeout(resolve, POLL_INTERVAL_MS));
    }
  }
}

async function adminRequest(token: string, path: string, init: RequestInit = {}): Promise<Response> {
  const response = await fetch(`${BASE_URL}/auth/admin/realms/${REALM}${path}`, {
    ...init,
    headers: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' },
  });
  if (!response.ok) {
    throw new Error(`Keycloak admin request ${path} failed with ${String(response.status)}`);
  }
  return response;
}

async function adminToken(): Promise<string> {
  const response = await fetch(`${BASE_URL}/auth/realms/master/protocol/openid-connect/token`, {
    method: 'POST',
    body: new URLSearchParams({ grant_type: 'password', client_id: 'admin-cli', ...KEYCLOAK_ADMIN }),
  });
  const { access_token: token } = (await response.json()) as { access_token: string };
  return token;
}

interface ClientRepresentation {
  id: string;
  redirectUris: string[];
  webOrigins: string[];
  attributes: Record<string, string>;
}

/** Allows the client to redirect to the test environment and creates the test user (idempotent). */
export async function prepareKeycloak(): Promise<void> {
  const token = await adminToken();
  const clients = (await (
    await adminRequest(token, `/clients?clientId=${CLIENT_ID}`)
  ).json()) as ClientRepresentation[];
  const client = clients[0];
  if (client === undefined) {
    throw new Error(`Client ${CLIENT_ID} missing in realm ${REALM}`);
  }
  const redirect = `${BASE_URL}/*`;
  if (!client.redirectUris.includes(redirect)) {
    const logoutKey = 'post.logout.redirect.uris';
    await adminRequest(token, `/clients/${client.id}`, {
      method: 'PUT',
      body: JSON.stringify({
        ...client,
        redirectUris: [...client.redirectUris, redirect],
        webOrigins: [...client.webOrigins, BASE_URL],
        attributes: { ...client.attributes, [logoutKey]: `${client.attributes[logoutKey] ?? ''}##${redirect}` },
      }),
    });
  }

  const users = (await (
    await adminRequest(token, `/users?exact=true&username=${TEST_USER.username}`)
  ).json()) as unknown[];
  if (users.length === 0) {
    await adminRequest(token, '/users', {
      method: 'POST',
      body: JSON.stringify({
        username: TEST_USER.username,
        firstName: TEST_USER.firstName,
        lastName: TEST_USER.lastName,
        email: `${TEST_USER.username}@example.test`,
        emailVerified: true,
        enabled: true,
        credentials: [{ type: 'password', value: TEST_USER.password, temporary: false }],
      }),
    });
  }
}

export async function setUpEnvironment(): Promise<void> {
  buildImages();
  startEnvironment();
  await waitUntilReady();
  await prepareKeycloak();
}
