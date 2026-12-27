import { expect, test } from '@playwright/test';

import { readGraph } from './graphApi.ts';
import { openNavigation, signIn } from './signIn.ts';
import { submitInput } from './submitInput.ts';

test('that a question should result into a streamed answer that rests on the task with its marker', async ({
  page,
  isMobile,
}, testInfo) => {
  // given
  const marker = `[e2e-ask-${testInfo.project.name}-${String(Date.now())}]`;
  await signIn(page);
  await submitInput(page, `Call the dentist ${marker}`);
  // The questions read their own copy of the elements; the graph is built from the same events.
  await expect
    .poll(async () => (await readGraph(page)).nodes.some((node) => node.label.includes(marker)), { timeout: 60_000 })
    .toBe(true);

  // when
  await openNavigation(page, isMobile);
  await page.getByRole('link', { name: 'Fragen' }).click();
  await expect(page.getByRole('heading', { level: 1, name: 'Fragen an Andy' })).toBeVisible();
  await page.getByRole('textbox', { name: 'Deine Frage' }).fill(`What is open? ${marker}`);
  await page.getByRole('button', { name: 'Fragen' }).click();

  // then
  await expect(page.getByText('E2E answer:')).toBeVisible({ timeout: 60_000 });
  await expect(
    page.getByRole('link', { name: new RegExp(`^Aufgabe: .*${marker.replace(/[[\]]/g, '\\$&')}`) }),
  ).toBeVisible();

  // when
  await page.reload();
  await page.getByRole('button', { name: `What is open? ${marker}`, exact: true }).click();

  // then
  await expect(page.getByText('E2E answer:')).toBeVisible();
});
