import { expect, test } from '@playwright/test';

import { openNavigation, signIn } from './signIn.ts';
import { submitInput } from './submitInput.ts';

test('that a manual item should result into an entry that can be checked and removed', async ({
  page,
  isMobile,
}, testInfo) => {
  // given
  const name = `Milk ${testInfo.project.name} ${String(Date.now())}`;
  await signIn(page);
  await openNavigation(page, isMobile);
  await page.getByRole('link', { name: /Einkauf & Haushalt/ }).click();
  await expect(page.getByRole('heading', { level: 1, name: 'Einkauf & Haushalt' })).toBeVisible();

  // when
  await page.getByRole('textbox', { name: 'Was fehlt?' }).fill(name);
  await page.getByRole('button', { name: 'Hinzufügen' }).click();

  // then
  await expect(page.getByRole('checkbox', { name: `${name} abhaken` })).toBeVisible();

  // when
  await page.getByRole('checkbox', { name: `${name} abhaken` }).click();

  // then
  await expect(page.getByRole('checkbox', { name: `${name} wieder öffnen` })).toBeVisible();

  // when
  await page.getByRole('button', { name: 'Abgehakte entfernen' }).click();

  // then
  await expect(page.getByText(name)).toBeHidden();
});

test('that an input about shopping should result into an item with its quantity', async ({
  page,
  isMobile,
}, testInfo) => {
  // given
  const marker = `[e2e-shopping-${testInfo.project.name}-${String(Date.now())}]`;
  await signIn(page);
  await openNavigation(page, isMobile);
  await page.getByRole('link', { name: /Einkauf & Haushalt/ }).click();
  await expect(page.getByRole('heading', { level: 1, name: 'Einkauf & Haushalt' })).toBeVisible();

  // when
  await submitInput(page, `We need milk ${marker}`);

  // then
  // The item appears through the push signal; the list is never polled. The stub always asks for two.
  const item = page.getByRole('listitem').filter({ hasText: marker });
  await expect(item).toBeVisible();
  await expect(item).toContainText('2');
  await page
    .getByRole('checkbox', { name: new RegExp(`E2E item \\(stub\\) .*${marker.replace(/[[\]-]/g, '\\$&')}`) })
    .click();
  await page.getByRole('button', { name: 'Abgehakte entfernen' }).click();
  await expect(item).toBeHidden();
});
