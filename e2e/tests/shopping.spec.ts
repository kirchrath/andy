import { expect, test } from '@playwright/test';

import { openNavigation, signIn } from './signIn.ts';
import { submitInput } from './submitInput.ts';

test('that an input should result into two items that can be ticked off and removed', async ({
  page,
  isMobile,
}, testInfo) => {
  // given
  const marker = `[e2e-shopping-${testInfo.project.name}-${String(Date.now())}]`;
  await signIn(page);
  await openNavigation(page, isMobile);
  await page.getByRole('link', { name: 'Einkauf & Haushalt' }).click();
  await expect(page.getByRole('heading', { level: 1, name: 'Einkauf & Haushalt' })).toBeVisible();

  // when
  await submitInput(page, `Milk and bread ${marker}`);

  // then
  // The items appear through the push signal of andy-shopping; the list is never polled.
  const milk = page.getByRole('listitem').filter({ hasText: `E2E milk` }).filter({ hasText: marker });
  const bread = page.getByRole('listitem').filter({ hasText: `E2E bread` }).filter({ hasText: marker });
  await expect(milk).toBeVisible();
  await expect(bread).toBeVisible();
  await expect(milk.getByText('2 l')).toBeVisible();
  await expect(milk.getByText('organic')).toBeVisible();
  await expect(page.getByRole('heading', { level: 2, name: 'E2E dairy' })).toBeVisible();

  // when
  await milk.getByRole('checkbox').click();

  // then
  await expect(milk.getByRole('checkbox')).toHaveAttribute('aria-checked', 'true');

  // when
  await page.getByRole('button', { name: 'Gekaufte entfernen' }).click();

  // then
  await expect(milk).toBeHidden();
  await expect(bread).toBeVisible();
});

test('that an item entered by hand should result into an entry that can be edited', async ({
  page,
  isMobile,
}, testInfo) => {
  // given
  const name = `Tea ${testInfo.project.name} ${String(Date.now())}`;
  await signIn(page);
  await openNavigation(page, isMobile);
  await page.getByRole('link', { name: 'Einkauf & Haushalt' }).click();

  // when
  await page.getByLabel('Artikel', { exact: true }).fill(name);
  await page.getByLabel('Menge').fill('1,5');
  await page.getByLabel('Einheit').fill('kg');
  await page.getByRole('button', { name: 'Hinzufügen' }).click();

  // then
  const entry = page.getByRole('listitem').filter({ hasText: name });
  await expect(entry).toBeVisible();
  await expect(entry.getByText('1.5 kg')).toBeVisible();

  // when
  await entry.getByRole('link').dispatchEvent('click');
  await page.getByLabel('Notiz').fill('green');
  await page.getByRole('button', { name: 'Speichern' }).click();

  // then
  await expect(
    page.getByText('Bearbeitet: Neue Analyse-Ergebnisse überschreiben deine Änderungen nicht mehr.'),
  ).toBeVisible();
});
