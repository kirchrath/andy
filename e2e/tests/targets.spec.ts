import { expect, test, type APIRequestContext, type Page } from '@playwright/test';

import { openNavigation, signIn, tenantPath } from './signIn.ts';
import { submitInput } from './submitInput.ts';

const CALDAV_URL = 'http://provider-stub:8080/caldav/';
const STUB = '/oauth-stub';

interface StubState {
  caldav: Record<string, string>;
  lists: Record<string, string>;
  tasks: Record<string, { title: string; status: string; list: string }>;
}

// The test user has one target per kind and one source per account in the shared tenant, so these tests run one after
// the other and only on the desktop; each one removes what it made.
test.describe.configure({ mode: 'serial' });
test.beforeEach(({ isMobile }) => {
  test.skip(isMobile, 'Targets and sources are shared by the test user, one run is enough.');
});

async function state(request: APIRequestContext): Promise<StubState> {
  const response = await request.get(`${STUB}/state`);
  return (await response.json()) as StubState;
}

/** The iCalendar entries the CalDAV stub holds, without the line folding. */
async function entries(request: APIRequestContext): Promise<string[]> {
  return Object.values((await state(request)).caldav).map((entry) => entry.replaceAll('\r\n ', ''));
}

/** The tenant registers its own OAuth app at the provider (the stub accepts any client). */
async function setUpGoogleApplication(page: Page): Promise<void> {
  await page.goto(tenantPath('/settings/oauth'));
  await page.getByLabel('Client-ID').fill('e2e-client');
  await page.getByLabel('Client-Secret').fill('e2e-client-secret');
  await page.getByRole('button', { name: 'Speichern' }).click();
  await expect(page.getByText('Ein Secret ist gespeichert')).toBeVisible();
}

async function createTarget(page: Page, type: string, kind: string, name: string): Promise<void> {
  await page.goto(tenantPath('/settings/targets/new'));
  await page.getByLabel('Art des Ziels').selectOption(type);
  await page.getByLabel('Übertragen werden').selectOption(kind);
  await page.getByLabel('Name', { exact: true }).fill(name);
  if (type === 'CALDAV') {
    await page.getByLabel('Adresse (https)').fill(CALDAV_URL);
    await page.getByLabel('Benutzername').fill('me');
    await page.getByLabel('Passwort oder Token').fill('secret');
  }
  await page.getByRole('button', { name: 'Speichern' }).click();
  await expect(page.getByRole('heading', { level: 1, name: 'Einstellungen' })).toBeVisible();
  await expect(page.getByText(name)).toBeVisible();
}

async function deleteEntry(page: Page, list: 'targets' | 'sources', name: string): Promise<void> {
  await page.goto(tenantPath(`/settings/${list}`));
  await page.getByRole('link', { name, exact: true }).click();
  await page.getByRole('button', { name: 'Löschen' }).click();
  await page.getByRole('button', { name: 'Ja, löschen' }).click();
  await expect(page.getByText(name)).toBeHidden();
}

/** Gives the consent at the stub: the browser is sent to it and straight back to the callback of Andy. */
async function connect(page: Page, list: 'targets' | 'sources', name: string, button: string): Promise<void> {
  await page.goto(tenantPath(`/settings/${list}`));
  await page.getByRole('listitem').filter({ hasText: name }).getByRole('button', { name: button }).click();
  await expect(page.getByText('is connected. You can close this window.')).toBeVisible();
  await page.goto(tenantPath(`/settings/${list}`));
  await expect(page.getByRole('listitem').filter({ hasText: name }).getByText('· verbunden')).toBeVisible();
}

async function addShoppingItem(page: Page, isMobile: boolean, text: string): Promise<void> {
  await page.goto(tenantPath());
  await openNavigation(page, isMobile);
  await page.getByRole('link', { name: /Einkauf & Haushalt/ }).click();
  await page.getByRole('textbox', { name: 'Was fehlt?' }).fill(text);
  await page.getByRole('button', { name: 'Hinzufügen' }).click();
  await expect(page.getByRole('checkbox', { name: `${text} abhaken` })).toBeVisible();
}

test('that a CalDAV target should receive tasks and the shopping list with checking and deleting', async ({
  page,
  request,
  isMobile,
}) => {
  // given
  const stamp = String(Date.now());
  await signIn(page);
  await createTarget(page, 'CALDAV', 'TASK', 'E2E CalDAV tasks');

  // when
  await page
    .getByRole('listitem')
    .filter({ hasText: 'E2E CalDAV tasks' })
    .getByRole('button', { name: 'Testen' })
    .click();

  // then
  await expect(page.getByText('Verbindung ok.')).toBeVisible();

  // when
  const marker = `[e2e-target-${stamp}]`;
  await submitInput(page, `Pay the rent ${marker}`);

  // then the task is a VTODO in the calendar
  await expect
    .poll(async () => (await entries(request)).find((entry) => entry.includes(marker)), { timeout: 30_000 })
    .toContain('BEGIN:VTODO');

  // given an item that is on the list before the shopping target exists
  const bread = `Bread ${stamp}`;
  const milk = `Milk ${stamp}`;
  await addShoppingItem(page, isMobile, bread);

  // when the target is made, the open item is transferred
  await createTarget(page, 'CALDAV', 'SHOPPING', 'E2E CalDAV shopping');

  // then
  await expect
    .poll(async () => (await entries(request)).find((entry) => entry.includes(`SUMMARY:${bread}`)), { timeout: 30_000 })
    .toContain('STATUS:NEEDS-ACTION');

  // when a new item is added and checked
  await addShoppingItem(page, isMobile, milk);
  await expect
    .poll(async () => (await entries(request)).some((entry) => entry.includes(`SUMMARY:${milk}`)), { timeout: 30_000 })
    .toBe(true);
  await page.getByRole('checkbox', { name: `${milk} abhaken` }).click();

  // then it is completed
  await expect
    .poll(async () => (await entries(request)).find((entry) => entry.includes(`SUMMARY:${milk}`)), { timeout: 30_000 })
    .toContain('STATUS:COMPLETED');

  // when the checked items are removed
  await page.getByRole('button', { name: 'Abgehakte entfernen' }).click();

  // then the entry is deleted in the calendar, the open one stays
  await expect
    .poll(async () => (await entries(request)).some((entry) => entry.includes(`SUMMARY:${milk}`)), { timeout: 30_000 })
    .toBe(false);
  expect((await entries(request)).some((entry) => entry.includes(`SUMMARY:${bread}`))).toBe(true);

  // cleanup
  await page.getByRole('checkbox', { name: `${bread} abhaken` }).click();
  await page.getByRole('button', { name: 'Abgehakte entfernen' }).click();
  await deleteEntry(page, 'targets', 'E2E CalDAV shopping');
  await deleteEntry(page, 'targets', 'E2E CalDAV tasks');
});

test('that a Google target should be connected, receive the shopping list in its own list and ask to be connected again', async ({
  page,
  request,
  isMobile,
}) => {
  // given
  const stamp = String(Date.now());
  await signIn(page);
  await setUpGoogleApplication(page);
  await createTarget(page, 'GOOGLE_TASKS', 'SHOPPING', 'E2E Google shopping');
  await expect(
    page.getByRole('listitem').filter({ hasText: 'E2E Google shopping' }).getByText('nicht verbunden'),
  ).toBeVisible();

  // when the member gives the consent
  await connect(page, 'targets', 'E2E Google shopping', 'Verbinden');

  // then a new item is in the list "Einkauf", and checking it completes the task
  const eggs = `Eggs ${stamp}`;
  await addShoppingItem(page, isMobile, eggs);
  const task = async () => Object.values((await state(request)).tasks).find((found) => found.title === eggs);
  await expect.poll(async () => (await task())?.status, { timeout: 30_000 }).toBe('needsAction');
  const current = await state(request);
  expect(current.lists[(await task())?.list ?? '']).toBe('Einkauf');
  await page.getByRole('checkbox', { name: `${eggs} abhaken` }).click();
  await expect.poll(async () => (await task())?.status, { timeout: 30_000 }).toBe('completed');

  // when the provider refuses the sign-in (the member withdrew the access)
  await request.post(`${STUB}/control/revoke`);
  const butter = `Butter ${stamp}`;
  await addShoppingItem(page, isMobile, butter);

  // then the target is paused and the member is told
  await page.goto(tenantPath('/notifications'));
  await expect(page.getByText('Das Ziel „E2E Google shopping“ muss neu verbunden werden.')).toBeVisible({
    timeout: 30_000,
  });

  // when the member connects it again
  await page.getByRole('link', { name: 'Beheben' }).first().click();
  await connect(page, 'targets', 'E2E Google shopping', 'Neu verbinden');

  // then the message is gone and the waiting item arrives
  await page.goto(tenantPath('/notifications'));
  await expect(page.getByText('Das Ziel „E2E Google shopping“ muss neu verbunden werden.')).toBeHidden();
  await expect
    .poll(async () => Object.values((await state(request)).tasks).some((found) => found.title === butter), {
      timeout: 30_000,
    })
    .toBe(true);

  // cleanup
  await page.goto(tenantPath());
  await deleteEntry(page, 'targets', 'E2E Google shopping');
});

test('that a source at a provider should be connected and a refused sign-in should ask to connect it again', async ({
  page,
  request,
}) => {
  // given the provider refuses every refresh token, so the first reading fails at once
  await request.post(`${STUB}/control/refuse`);
  try {
    await signIn(page);
    await setUpGoogleApplication(page);
    await page.goto(tenantPath('/settings/sources/new'));
    await page.getByLabel('Art').selectOption('MAIL_GMAIL');
    await page.getByLabel('Name', { exact: true }).fill('E2E Gmail');
    await page.getByLabel('Konto (E-Mail-Adresse)').fill('anna@example.org');
    await page.getByRole('button', { name: 'Speichern' }).click();
    await expect(page.getByText('E2E Gmail')).toBeVisible();

    // when the member gives the consent
    await connect(page, 'sources', 'E2E Gmail', 'Verbinden');

    // then the member is told that the source needs to be connected again
    await page.goto(tenantPath('/notifications'));
    await expect(page.getByText('Die Quelle „E2E Gmail“ muss neu verbunden werden.')).toBeVisible({ timeout: 30_000 });
  } finally {
    await request.post(`${STUB}/control/accept`);
  }

  // cleanup
  await deleteEntry(page, 'sources', 'E2E Gmail');
  await page.goto(tenantPath('/notifications'));
  await expect(page.getByText('Die Quelle „E2E Gmail“ muss neu verbunden werden.')).toBeHidden();
  await page.goto(tenantPath('/settings/oauth'));
  await page.getByRole('button', { name: 'Entfernen' }).click();
  await expect(page.getByText('Kein Secret gespeichert')).toBeVisible();
});
