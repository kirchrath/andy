import { execFileSync } from 'node:child_process';
import { writeFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';

import {
  ADMIN_CLIENT_ID,
  ADMIN_REALM,
  ANDY_ADMIN_IMAGE,
  ANDY_IMAGE,
  BASE_URL,
  CLIENT_ID,
  FRONTEND_IMAGE,
  KEYCLOAK_ADMIN,
  OPERATOR,
  REALM,
  SERVICE_SECRET,
  TENANT_FILE,
  TENANT_NAME,
  TEST_USER,
  TEST_USER_EMAIL,
} from './settings.ts';

const E2E_DIR = fileURLToPath(new URL('..', import.meta.url));
const FRONTEND_DIR = fileURLToPath(new URL('../../frontend', import.meta.url));
const REPOSITORY_DIR = fileURLToPath(new URL('../..', import.meta.url));
const BACKENDS = [
  { module: 'andy', image: ANDY_IMAGE },
  { module: 'andy-admin', image: ANDY_ADMIN_IMAGE },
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
  for (const { module, image } of BACKENDS) {
    // One Maven wrapper in the repository root builds a service and the modules it needs.
    run(
      './mvnw',
      ['-B', '-q', '-pl', module, '-am', 'package', 'jib:dockerBuild', '-DskipTests', `-Djib.to.image=${image}`],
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
    () => isReady(`${BASE_URL}/auth/realms/${ADMIN_REALM}/.well-known/openid-configuration`),
    () => isReady(`${BASE_URL}/api/andy/actuator/health`, '"UP"'),
    () => isReady(`${BASE_URL}/api/andy-admin/actuator/health`, '"UP"'),
    () => isReady(`${BASE_URL}/`),
  ];
  for (const check of checks) {
    await waitFor(check);
  }
}

async function waitFor(check: () => Promise<boolean>): Promise<void> {
  const deadline = Date.now() + READY_TIMEOUT_MS;
  while (!(await check())) {
    if (Date.now() > deadline) {
      throw new Error('The end-to-end environment did not become ready in time');
    }
    await new Promise((resolve) => setTimeout(resolve, POLL_INTERVAL_MS));
  }
}

async function adminRequest(token: string, realm: string, path: string, init: RequestInit = {}): Promise<Response> {
  const response = await fetch(`${BASE_URL}/auth/admin/realms/${realm}${path}`, {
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
  redirectUris?: string[];
  webOrigins?: string[];
  attributes?: Record<string, string>;
  [key: string]: unknown;
}

async function findClient(token: string, realm: string, clientId: string): Promise<ClientRepresentation> {
  const clients = (await (
    await adminRequest(token, realm, `/clients?clientId=${clientId}`)
  ).json()) as ClientRepresentation[];
  const client = clients[0];
  if (client === undefined) {
    throw new Error(`Client ${clientId} missing in realm ${realm}`);
  }
  return client;
}

async function updateClient(
  token: string,
  realm: string,
  client: ClientRepresentation,
  changes: Partial<ClientRepresentation>,
): Promise<void> {
  await adminRequest(token, realm, `/clients/${client.id}`, {
    method: 'PUT',
    body: JSON.stringify({ ...client, ...changes }),
  });
}

async function ensureUser(
  token: string,
  realm: string,
  username: string,
  password: string,
  extra: object,
): Promise<string> {
  const find = async (): Promise<{ id: string }[]> =>
    (await (await adminRequest(token, realm, `/users?exact=true&username=${username}`)).json()) as { id: string }[];
  if ((await find()).length === 0) {
    await adminRequest(token, realm, '/users', {
      method: 'POST',
      body: JSON.stringify({
        username,
        firstName: 'Test',
        lastName: username,
        email: `${username}@example.test`,
        emailVerified: true,
        enabled: true,
        credentials: [{ type: 'password', value: password, temporary: false }],
        ...extra,
      }),
    });
  }
  const [user] = await find();
  return (user as { id: string }).id;
}

/** Allows the clients to redirect to the test environment and sets the secrets of the service accounts. */
async function prepareClients(token: string): Promise<void> {
  const frontend = await findClient(token, REALM, CLIENT_ID);
  const redirect = `${BASE_URL}/*`;
  if (!(frontend.redirectUris ?? []).includes(redirect)) {
    const logoutKey = 'post.logout.redirect.uris';
    const attributes = frontend.attributes ?? {};
    await updateClient(token, REALM, frontend, {
      redirectUris: [...(frontend.redirectUris ?? []), redirect],
      webOrigins: [...(frontend.webOrigins ?? []), BASE_URL],
      attributes: { ...attributes, [logoutKey]: `${attributes[logoutKey] ?? ''}##${redirect}` },
    });
  }
  for (const clientId of ['andy', 'andy-admin']) {
    await updateClient(token, REALM, await findClient(token, REALM, clientId), { secret: SERVICE_SECRET });
  }
  // The global setup signs the operator in with the password, as the admin frontend would via the browser.
  const adminFrontend = await findClient(token, ADMIN_REALM, ADMIN_CLIENT_ID);
  await updateClient(token, ADMIN_REALM, adminFrontend, { directAccessGrantsEnabled: true });
}

async function operatorToken(): Promise<string> {
  const response = await fetch(`${BASE_URL}/auth/realms/${ADMIN_REALM}/protocol/openid-connect/token`, {
    method: 'POST',
    body: new URLSearchParams({ grant_type: 'password', client_id: ADMIN_CLIENT_ID, ...OPERATOR }),
  });
  const { access_token: token } = (await response.json()) as { access_token: string };
  return token;
}

async function operatorRequest(path: string, init: RequestInit = {}): Promise<Response> {
  const response = await fetch(`${BASE_URL}/api/andy-admin${path}`, {
    ...init,
    headers: { Authorization: `Bearer ${await operatorToken()}`, 'Content-Type': 'application/json' },
  });
  if (!response.ok) {
    throw new Error(`andy-admin request ${path} failed with ${String(response.status)}`);
  }
  return response;
}

/**
 * Creates the test tenant like the operator would (andy-admin) and waits until the test user is its owner. The owner is
 * the existing test user, so andy-admin only sets the tenant in its Keycloak attribute.
 */
async function createTenant(token: string, userId: string): Promise<string> {
  const response = await operatorRequest('/tenants', {
    method: 'POST',
    body: JSON.stringify({ name: TENANT_NAME, ownerEmail: TEST_USER_EMAIL }),
  });
  const { id } = (await response.json()) as { id: string };
  await waitFor(async () => {
    const tenant = (await (await operatorRequest(`/tenants/${id}`)).json()) as { data: { status: string } };
    if (tenant.data.status === 'FAILED') {
      throw new Error('andy-admin could not create the test tenant');
    }
    const user = (await (await adminRequest(token, REALM, `/users/${userId}`)).json()) as {
      attributes?: Record<string, string[]>;
    };
    return tenant.data.status === 'ACTIVE' && (user.attributes?.['andy_tenants'] ?? []).some((v) => v.includes(id));
  });
  return id;
}

/** Prepares Keycloak, creates the test user and the operator and the test tenant (idempotent except the tenant). */
export async function prepareKeycloak(): Promise<string> {
  const token = await adminToken();
  await prepareClients(token);
  const userId = await ensureUser(token, REALM, TEST_USER.username, TEST_USER.password, {
    firstName: TEST_USER.firstName,
    lastName: TEST_USER.lastName,
    email: TEST_USER_EMAIL,
  });
  const operatorId = await ensureUser(token, ADMIN_REALM, OPERATOR.username, OPERATOR.password, {});
  const role = (await (await adminRequest(token, ADMIN_REALM, '/roles/operator')).json()) as {
    id: string;
    name: string;
  };
  await adminRequest(token, ADMIN_REALM, `/users/${operatorId}/role-mappings/realm`, {
    method: 'POST',
    body: JSON.stringify([role]),
  });
  return createTenant(token, userId);
}

export async function setUpEnvironment(): Promise<void> {
  buildImages();
  startEnvironment();
  await waitUntilReady();
  writeFileSync(TENANT_FILE, await prepareKeycloak());
}
