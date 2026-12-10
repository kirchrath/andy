import { expect, test, type APIRequestContext } from '@playwright/test';

const TOKEN = 'e2e-local-token';
const AUTHORIZATION = { Authorization: `Bearer ${TOKEN}` };

interface TenantItem {
  id: string;
  name: string;
  role: string;
}

async function startTenant(request: APIRequestContext): Promise<TenantItem> {
  const response = await request.get('/api/andy/tenants', { headers: AUTHORIZATION });
  const tenants = (await response.json()) as TenantItem[];
  const first = tenants[0];
  if (first === undefined) {
    throw new Error('The local edition has no tenant');
  }
  return first;
}

test('that opening the page with the token should result into the app in the start tenant without a sign-in', async ({
  page,
  request,
}) => {
  // given
  const tenant = await startTenant(request);

  // when
  await page.goto(`/#token=${TOKEN}`);

  // then
  await expect(page.getByRole('heading', { level: 1, name: 'Was steht an?' })).toBeVisible();
  expect(page.url()).not.toContain('token');
  expect(page.url()).toContain(`/t/${tenant.id}`);
});

test('that the first start should result into the one tenant Persönlich owned by the local user', async ({
  request,
}) => {
  // when
  const response = await request.get('/api/andy/tenants', { headers: AUTHORIZATION });

  // then
  expect(response.status()).toBe(200);
  expect(await response.json()).toEqual([expect.objectContaining({ name: 'Persönlich', role: 'OWNER' })]);
});

test('that a request without the token should result into 401 and a foreign host into 403', async ({ request }) => {
  // when
  const withoutToken = await request.get('/api/andy/tenants');
  const foreignHost = await request.get('/api/andy/tenants', {
    headers: { Host: 'evil.example', ...AUTHORIZATION },
  });

  // then
  expect(withoutToken.status()).toBe(401);
  expect(foreignHost.status()).toBe(403);
});

test('that the OAuth callback should be reachable without the token and refuse an unknown state', async ({
  request,
}) => {
  // when
  const response = await request.get('/api/andy/oauth/callback?code=x&state=unknown');

  // then
  expect(response.status()).toBe(400);
});

test('that the only tenant should not be deleted', async ({ request }) => {
  // given
  const tenant = await startTenant(request);

  // when
  const response = await request.delete(`/api/andy/tenants/${tenant.id}`, { headers: AUTHORIZATION });

  // then
  expect(response.status()).toBe(409);
});

test('that a tenant should be created, renamed and deleted, and its schema should work', async ({ request }) => {
  // when
  const created = await request.post('/api/andy/tenants', { headers: AUTHORIZATION, data: { name: 'Work' } });

  // then
  expect(created.status()).toBe(201);
  const tenant = (await created.json()) as TenantItem;
  expect(tenant.role).toBe('OWNER');
  const tasks = await request.get(`/api/andy/t/${tenant.id}/tasks`, { headers: AUTHORIZATION });
  expect(tasks.status()).toBe(200);

  // when
  const renamed = await request.put(`/api/andy/tenants/${tenant.id}`, {
    headers: AUTHORIZATION,
    data: { name: 'Job' },
  });

  // then
  expect(renamed.status()).toBe(200);
  const list = (await (await request.get('/api/andy/tenants', { headers: AUTHORIZATION })).json()) as TenantItem[];
  expect(list.map((item) => item.name)).toContain('Job');

  // when
  const deleted = await request.delete(`/api/andy/tenants/${tenant.id}`, { headers: AUTHORIZATION });

  // then
  expect(deleted.status()).toBe(204);
  const gone = await request.get(`/api/andy/t/${tenant.id}/tasks`, { headers: AUTHORIZATION });
  expect(gone.status()).toBe(404);
});

test('that a project created in the app should result into a node of the graph through the in-process event bus', async ({
  page,
  request,
}) => {
  // given
  const tenant = await startTenant(request);
  const name = `Local ${String(Date.now())}`;
  await page.goto(`/#token=${TOKEN}`);
  await page.getByRole('link', { name: 'Projekte', exact: true }).click();

  // when
  await page.getByRole('link', { name: 'Neues Projekt' }).click();
  await page.getByLabel('Name').fill(name);
  await page.getByRole('button', { name: 'Anlegen' }).click();

  // then
  await expect(page.getByRole('heading', { level: 1, name })).toBeVisible();
  await expect
    .poll(async () => {
      const graph = await request.get(`/api/andy/t/${tenant.id}/graph?all=true&limit=100000`, {
        headers: AUTHORIZATION,
      });
      return JSON.stringify(await graph.json());
    })
    .toContain(name);
});

test('that the settings should offer the tabs for the AI, element types, sources and targets', async ({ page }) => {
  // given
  await page.goto(`/#token=${TOKEN}`);
  await page.getByRole('link', { name: 'Einstellungen', exact: true }).click();

  // when
  const tabs = page.getByRole('navigation', { name: 'Bereiche der Einstellungen' });

  // then
  for (const name of ['Quellen', 'Ziele', 'KI', 'Element-Typen']) {
    await expect(tabs.getByRole('link', { name })).toBeVisible();
  }
});

test('that the tenants should be created, renamed and deleted in the settings of the local edition', async ({
  page,
}) => {
  // given
  await page.goto(`/#token=${TOKEN}`);
  await page.getByRole('link', { name: 'Einstellungen', exact: true }).click();
  await page
    .getByRole('navigation', { name: 'Bereiche der Einstellungen' })
    .getByRole('link', { name: 'Mandanten' })
    .click();

  // when: a new tenant
  await page.getByRole('textbox', { name: 'Neuer Mandant' }).fill('Garten');
  await page.getByRole('button', { name: 'Anlegen' }).click();

  // then: the list is sorted by name
  const tenants = page.getByRole('listitem').filter({ has: page.getByRole('textbox', { name: 'Name' }) });
  // Garten and Gemüsegarten both sort before Persönlich.
  const garden = tenants.first();
  await expect(tenants).toHaveCount(2);
  await expect(garden.getByRole('textbox', { name: 'Name' })).toHaveValue('Garten');

  // when: renamed
  await garden.getByRole('textbox', { name: 'Name' }).fill('Gemüsegarten');
  await garden.getByRole('button', { name: 'Umbenennen' }).click();

  // then
  await expect(garden.getByRole('textbox', { name: 'Name' })).toHaveValue('Gemüsegarten');
  await expect(page.getByRole('combobox', { name: 'Mandant' })).toContainText('Gemüsegarten');

  // when: deleted
  await garden.getByRole('button', { name: 'Löschen' }).click();
  await page.getByRole('button', { name: 'Ja, löschen' }).click();

  // then: only the start tenant is left, and it cannot be deleted
  await expect(tenants).toHaveCount(1);
  await expect(page.getByRole('button', { name: 'Löschen' })).toHaveCount(0);
  await expect(page.getByText('Der letzte Mandant kann nicht gelöscht werden.')).toBeVisible();
});
