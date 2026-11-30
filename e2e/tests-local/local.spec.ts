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

test('that the settings should keep an AI provider and an email account of the local edition', async ({ page }) => {
  // The test of a provider that does not answer ends after the timeout of the service.
  test.setTimeout(120_000);
  // given
  await page.goto(`/#token=${TOKEN}`);
  await page.getByRole('link', { name: 'Einstellungen', exact: true }).click();
  await expect(page.getByRole('heading', { level: 1, name: 'Einstellungen' })).toBeVisible();
  await expect(page.getByText('Ohne KI-Einstellung')).toBeVisible();

  // when: the AI of the area work (a local model, no key needed)
  const work = page.getByRole('form', { name: 'KI für Beruflich' });
  await work.getByLabel('Modell').fill('llama3.2');
  await work.getByRole('button', { name: 'Speichern' }).click();

  // then: the setting is kept and the test of a not running Ollama says why not
  await expect(work.getByRole('button', { name: 'Verbindung testen' })).toBeEnabled();
  await work.getByRole('button', { name: 'Verbindung testen' }).click();
  await expect(work.getByText(/Die Verbindung schlägt fehl/)).toBeVisible({ timeout: 60_000 });

  // when: an email account
  const account = page.getByRole('form', { name: 'Postfach einrichten' });
  await account.getByLabel('Name').fill('work');
  await account.getByLabel('Benutzer (Adresse)').fill('me@example.org');
  await account.getByLabel('IMAP-Server').fill('imap.example.org');
  await account.getByRole('button', { name: 'Speichern' }).click();

  // then
  await expect(page.getByText('me@example.org · imap.example.org:993 · INBOX')).toBeVisible();
  await page.reload();
  await expect(page.getByText('me@example.org · imap.example.org:993 · INBOX')).toBeVisible();
});
