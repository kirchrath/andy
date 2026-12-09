import { expect, test } from '@playwright/test';

import { findEntry, openEntry } from './findEntry.ts';
import { openNavigation, signIn } from './signIn.ts';
import { submitInput } from './submitInput.ts';

test('that a manual contract should result into a contract with documents and an invoice', async ({
  page,
  isMobile,
}, testInfo) => {
  // given
  const title = `Internet ${testInfo.project.name} ${String(Date.now())}`;
  await signIn(page);
  await openNavigation(page, isMobile);
  await page.getByRole('link', { name: /Finanzen & Verträge/ }).click();
  await expect(page.getByRole('heading', { level: 1, name: 'Finanzen & Verträge' })).toBeVisible();

  // when
  await page.getByRole('link', { name: 'Neuer Vertrag' }).click();
  await page.getByLabel('Bezeichnung').fill(title);
  await page.getByLabel('Anbieter').fill('E2E Telecom');
  await page.getByRole('button', { name: 'Speichern' }).click();

  // then
  await expect(page.getByRole('heading', { level: 1, name: title })).toBeVisible();

  // when
  await page.getByLabel('Dateien auswählen').setInputFiles({
    name: 'contract.txt',
    mimeType: 'text/plain',
    buffer: Buffer.from('E2E contract text'),
  });

  // then
  await expect(page.getByRole('button', { name: 'contract.txt herunterladen' })).toBeVisible();

  // when
  await page.getByRole('button', { name: 'contract.txt löschen' }).click();

  // then
  await expect(page.getByRole('button', { name: 'contract.txt herunterladen' })).toBeHidden();

  // when
  await page.getByRole('link', { name: 'Rechnung anlegen' }).click();
  await page.getByLabel('Absender').fill('E2E Telecom');
  await page.getByLabel('Betrag').fill('29.99');
  await page.getByRole('button', { name: 'Speichern' }).click();

  // then
  await expect(page.getByRole('button', { name: 'Bezahlt' })).toBeVisible();
});

test('that inputs about a contract and an invoice should result into both', async ({ page, isMobile }, testInfo) => {
  // given
  const stamp = `${testInfo.project.name}-${String(Date.now())}`;
  const contract = `[e2e-contract-${stamp}]`;
  const invoice = `[e2e-invoice-${stamp}]`;
  await signIn(page);
  await openNavigation(page, isMobile);
  await page.getByRole('link', { name: /Finanzen & Verträge/ }).click();

  // when
  await submitInput(page, `Your new internet contract ${contract}`);
  await submitInput(page, `Please pay the invoice ${invoice}`);

  // then
  const contractEntry = await findEntry(page, contract);
  await expect(contractEntry).toContainText('E2E Telecom');
  await page.getByRole('link', { name: 'Rechnungen', exact: true }).click();
  const invoiceEntry = await findEntry(page, invoice);
  await expect(invoiceEntry).toContainText('59,90');

  // when
  await openEntry(invoiceEntry);

  // then
  await expect(page.getByRole('button', { name: 'Bezahlt' })).toBeVisible();
});
