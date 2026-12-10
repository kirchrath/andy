import { expect, test } from '@playwright/test';

import { findEntry } from './findEntry.ts';
import { openNavigation, signIn } from './signIn.ts';

test('that submitting an input should result into an analysed entry and its task', async ({
  page,
  isMobile,
}, testInfo) => {
  // given
  await signIn(page);
  const marker = `[e2e-quick-${testInfo.project.name}-${String(Date.now())}]`;
  const text = `Pay the electricity bill ${marker}`;
  await page.getByRole('textbox', { name: 'Eingabe' }).fill(text);

  // when
  await page.getByRole('button', { name: 'Absenden' }).click();

  // then
  await expect(page.getByRole('textbox', { name: 'Eingabe' })).toHaveValue('');
  const entry = page.getByRole('listitem').filter({ hasText: text });
  await expect(entry).toBeVisible();
  // The status changes through the push signal; the list is never polled.
  await expect(entry.getByText('Analysiert', { exact: true })).toBeVisible();

  // when
  await openNavigation(page, isMobile);
  await page.getByRole('link', { name: 'Aufgaben', exact: true }).click();

  // then
  await expect(await findEntry(page, `E2E task (stub) ${marker}`)).toBeVisible();
});
