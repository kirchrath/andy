import { expect, test } from '@playwright/test';

import { openNavigation, signIn, tenantPath } from './signIn.ts';

test('that choosing an area should result into its page', async ({ page, isMobile }) => {
  // given
  await signIn(page);
  await openNavigation(page, isMobile);

  // when
  await page
    .getByRole('navigation', { name: 'Hauptnavigation' })
    .getByRole('link', { name: /Einkauf & Haushalt/ })
    .click();

  // then
  await expect(page).toHaveURL(tenantPath('/shopping'));
  await expect(page.getByRole('heading', { name: 'Einkauf & Haushalt' })).toBeVisible();
  await expect(page.getByRole('textbox', { name: 'Was fehlt?' })).toBeVisible();
});

test('that the navigation should result into a collapsible rail on desktop and an overlay on phones', async ({
  page,
  isMobile,
}) => {
  // given
  await signIn(page);

  // when
  if (isMobile) {
    await openNavigation(page, isMobile);
  } else {
    await page.getByRole('button', { name: 'Einklappen' }).click();
  }

  // then
  if (isMobile) {
    await expect(page.getByRole('link', { name: 'Schnelleingabe' })).toBeVisible();
    await page.getByRole('button', { name: 'Navigation schließen' }).click();
    await expect(page.getByRole('link', { name: 'Schnelleingabe' })).not.toBeInViewport();
  } else {
    await expect(page.getByRole('button', { name: 'Ausklappen' })).toBeVisible();
    await page.reload();
    await expect(page.getByRole('button', { name: 'Ausklappen' })).toBeVisible();
  }
});

test('that switching to english should result into english texts', async ({ page }) => {
  // given
  await signIn(page);

  // when
  await page.getByRole('button', { name: 'Englisch' }).click();

  // then
  await expect(page.getByRole('heading', { name: "What's on your mind?" })).toBeVisible();
  await expect(page.getByRole('textbox', { name: 'Input' })).toBeVisible();
});
