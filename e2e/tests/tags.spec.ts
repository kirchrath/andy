import { expect, test } from '@playwright/test';

import { findEntry, openEntry } from './findEntry.ts';
import { openNavigation, signIn } from './signIn.ts';
import { submitInput } from './submitInput.ts';

test('that tags of the analysis should be shown, own tags added and the list filtered by a tag', async ({
  page,
  isMobile,
}, testInfo) => {
  // given
  const marker = `[e2e-tags-${testInfo.project.name}-${String(Date.now())}]`;
  const ownTag = `own-${String(Date.now())}`;
  await signIn(page);
  await openNavigation(page, isMobile);
  await page.getByRole('link', { name: 'Aufgaben' }).click();
  await expect(page.getByRole('heading', { level: 1, name: 'Aufgaben' })).toBeVisible();

  // when
  await submitInput(page, `Buy a present ${marker}`);

  // then
  // The stub sends "E2E-KI" and "errands"; the tags are stored in lowercase.
  const task = await findEntry(page, marker);
  await expect(task.getByText('e2e-ki')).toBeVisible();
  await expect(task.getByText('errands')).toBeVisible();

  // when
  await openEntry(task);
  await page.getByRole('combobox', { name: 'Tags', exact: true }).fill(ownTag);
  await page.getByRole('combobox', { name: 'Tags', exact: true }).press('Enter');
  await page.getByRole('button', { name: 'Tag errands entfernen' }).click();
  await page.getByRole('button', { name: 'Speichern' }).click();

  // then
  await expect(
    page.getByText('Bearbeitet: Neue Analyse-Ergebnisse überschreiben deine Änderungen nicht mehr.'),
  ).toBeVisible();
  await expect(page.getByRole('button', { name: `Tag ${ownTag} entfernen` })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Tag errands entfernen' })).toBeHidden();

  // when
  await page.getByRole('main').getByRole('link', { name: 'Aufgaben' }).click();
  await page.getByRole('combobox', { name: 'Tag', exact: true }).selectOption(ownTag);

  // then
  const filtered = page.getByRole('listitem').filter({ hasText: marker });
  await expect(filtered).toBeVisible();
  await expect(filtered.getByText(ownTag)).toBeVisible();
  await expect(filtered.getByText('errands')).toBeHidden();

  // The list shows only the first 20 open tasks; a finished task keeps it short for the other tests.
  await openEntry(filtered);
  await page.getByRole('button', { name: 'Erledigen' }).click();
  await expect(page.getByRole('button', { name: 'Wieder öffnen' })).toBeVisible();
});

test('that the tags of an alert should be saved at once and be listed', async ({ page, isMobile }, testInfo) => {
  // given
  const marker = `[e2e-alert-tags-${testInfo.project.name}-${String(Date.now())}]`;
  await signIn(page);
  await openNavigation(page, isMobile);
  await page.getByRole('link', { name: 'Warnungen' }).click();
  await submitInput(page, `Disk almost full ${marker}`);
  const alert = page.getByRole('listitem').filter({ hasText: marker });
  await expect(alert).toBeVisible();
  await expect(alert.getByText('disk')).toBeVisible();

  // when
  await alert.getByRole('link').click();
  await page.getByRole('combobox', { name: 'Tags', exact: true }).fill('night shift');
  await page.getByRole('combobox', { name: 'Tags', exact: true }).press('Enter');

  // then
  await expect(page.getByRole('button', { name: 'Tag night shift entfernen' })).toBeVisible();

  // when
  await page.getByRole('main').getByRole('link', { name: 'Warnungen' }).click();

  // then
  await expect(page.getByRole('listitem').filter({ hasText: marker }).getByText('night shift')).toBeVisible();
});

test('that notes and appointments should show the tags of the analysis', async ({ page, isMobile }, testInfo) => {
  // given
  const noteMarker = `[e2e-note-tags-${testInfo.project.name}-${String(Date.now())}]`;
  const appointmentMarker = `[e2e-appointment-tags-${testInfo.project.name}-${String(Date.now())}]`;
  await signIn(page);
  await openNavigation(page, isMobile);

  // when
  await page.getByRole('link', { name: 'Notizen' }).click();
  await submitInput(page, `Minutes ${noteMarker}`);

  // then
  await expect(page.getByRole('listitem').filter({ hasText: noteMarker }).getByText('e2e-ki')).toBeVisible();

  // when
  await openNavigation(page, isMobile);
  await page.getByRole('link', { name: 'Termine' }).click();
  await submitInput(page, `Dentist tomorrow ${appointmentMarker}`);

  // then
  await expect(page.getByRole('listitem').filter({ hasText: appointmentMarker }).getByText('e2e-ki')).toBeVisible();
});
