import { expect, test } from '@playwright/test';

import { signIn } from './signIn.ts';

test('that saving the AI setting with the stub should result into a working connection test', async ({ page }) => {
  // given
  await signIn(page, '/settings/ai');
  await page.getByLabel('Anbieter').selectOption('OPENAI');
  await page.getByLabel('Basis-URL').fill('http://ai-stub:8000');
  await page.getByLabel('Modell').fill('stub');
  await page.getByLabel('API-Key').fill('e2e');

  // when
  await page.getByRole('button', { name: 'Speichern' }).click();

  // then
  await expect(page.getByText('Ein Key ist gespeichert.')).toBeVisible();

  // when
  await page.getByRole('button', { name: 'Verbindung testen' }).click();

  // then
  await expect(page.getByRole('status')).toContainText('Die KI antwortet');
});
