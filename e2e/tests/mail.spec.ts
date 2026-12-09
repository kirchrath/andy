import { expect, test } from '@playwright/test';

import { sendMail } from './sendMail.ts';
import { signIn } from './signIn.ts';

test('that an email source should result into analyzed inputs for new emails', async ({ page }, testInfo) => {
  // given
  const marker = `[e2e-mail-${testInfo.project.name}-${String(Date.now())}]`;
  await signIn(page, '/settings/sources/new');
  await page.getByLabel('Art').selectOption('MAIL_IMAP');
  await page.getByLabel('Name', { exact: true }).fill(`E2E mailbox ${testInfo.project.name}`);
  await page.getByLabel('Server').fill('greenmail');
  await page.getByLabel('Port (Standard 993)').fill('3993');
  await page.getByLabel('Benutzername').fill('andy@andy.test');
  await page.getByLabel('Passwort oder Token').fill('andy-e2e');

  // when
  await page.getByRole('button', { name: 'Speichern' }).click();

  // then
  await expect(page.getByRole('heading', { level: 1, name: 'Einstellungen' })).toBeVisible();
  await expect(page.getByText(`E2E mailbox ${testInfo.project.name}`)).toBeVisible();

  // when
  await sendMail(`Invoice ${marker}`, 'Please pay 42 EUR by Friday.');
  await page.goto(page.url().replace(/\/settings.*/, ''));

  // then
  // andy reads the mailbox every few seconds and shows the input through its push signal; the list is never polled.
  const list = page.getByRole('region', { name: 'Letzte Eingaben' });
  const input = list.getByRole('listitem').filter({ hasText: marker }).first();
  await expect(input).toBeVisible({ timeout: 30_000 });
  await expect(input.getByText('Analysiert')).toBeVisible();
});
