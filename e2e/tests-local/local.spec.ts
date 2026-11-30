import { expect, test } from '@playwright/test';

const TOKEN = 'e2e-local-token';

test('that opening the page with the token should result into the app without a sign-in', async ({ page }) => {
  // when
  await page.goto(`/#token=${TOKEN}`);

  // then
  await expect(page.getByRole('heading', { level: 1, name: 'Was steht an?' })).toBeVisible();
  expect(page.url()).not.toContain('token');
});

test('that a request without the token should result into 401 and a foreign host into 403', async ({ request }) => {
  // when
  const withoutToken = await request.get('/api/andy-task/tasks');
  const foreignHost = await request.get('/api/andy-task/tasks', {
    headers: { Host: 'evil.example', Authorization: `Bearer ${TOKEN}` },
  });

  // then
  expect(withoutToken.status()).toBe(401);
  expect(foreignHost.status()).toBe(403);
});

test('that a project created in the app should result into a node of the graph through the in-process event bus', async ({
  page,
  request,
}) => {
  // given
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
      const graph = await request.get('/api/andy-graph/graph', { headers: { Authorization: `Bearer ${TOKEN}` } });
      return JSON.stringify(await graph.json());
    })
    .toContain(name);
});
