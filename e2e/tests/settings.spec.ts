import { expect, test } from '@playwright/test';

import { signIn } from './signIn.ts';

test('that switching an element type off should result into a saved setting that can be switched on again', async ({
  page,
}) => {
  // given
  await signIn(page, '/settings/element-types');
  const target = page.getByRole('checkbox', { name: 'Rechnungen' });
  await expect(target).toBeChecked();
  await expect(page.getByRole('checkbox')).toHaveCount(6);

  // when
  await target.click();
  await expect(target).not.toBeChecked();
  await page.reload();

  // then
  await expect(page.getByRole('checkbox', { name: 'Rechnungen' })).not.toBeChecked();

  // when
  await page.getByRole('checkbox', { name: 'Rechnungen' }).click();
  await page.reload();

  // then
  await expect(page.getByRole('checkbox', { name: 'Rechnungen' })).toBeChecked();
});

test('that the settings should result into tabs for the AI, element types, sources and targets', async ({ page }) => {
  // given
  await signIn(page, '/settings');

  // when
  const tabs = page.getByRole('navigation', { name: 'Bereiche der Einstellungen' });

  // then
  for (const name of ['Quellen', 'Ziele', 'KI', 'Element-Typen']) {
    await expect(tabs.getByRole('link', { name })).toBeVisible();
  }
  await expect(page.getByText('Noch keine Quellen.').or(page.getByRole('list').first())).toBeVisible();

  // when
  await tabs.getByRole('link', { name: 'Ziele' }).click();

  // then
  await expect(page.getByRole('link', { name: 'Neues Ziel' })).toBeVisible();
});
