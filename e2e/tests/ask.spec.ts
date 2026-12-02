import { expect, test } from '@playwright/test';

import { findEntry } from './findEntry.ts';
import { openNavigation, signIn } from './signIn.ts';
import { submitInput } from './submitInput.ts';

test('that asking Andy should find the task of the read model and show the answer with its source', async ({
  page,
  isMobile,
}, testInfo) => {
  // given
  const marker = `[e2e-ask-${testInfo.project.name}-${String(Date.now())}]`;
  await signIn(page);
  await submitInput(page, `Call the tax adviser ${marker}`);

  // when
  await openNavigation(page, isMobile);
  await page.getByRole('link', { name: 'Fragen', exact: true }).click();
  await expect(page.getByRole('heading', { level: 1, name: 'Fragen an Andy' })).toBeVisible();
  await page.getByRole('group', { name: 'Lebensbereich der Frage' }).getByRole('button', { name: 'Privat' }).click();

  // then: the task reaches andy-ask through the events first, so the question is repeated until the answer cites it
  await expect(async () => {
    await page.getByRole('textbox', { name: 'Frage' }).fill(`Which tasks mention ${marker}?`);
    await page.getByRole('button', { name: 'Fragen', exact: true }).click();
    await expect(page.getByText(/One hit/)).toBeVisible({ timeout: 10_000 });
    await expect(
      page
        .getByRole('list', { name: 'Quellen' })
        .getByRole('link', { name: new RegExp(marker.replace(/[[\]]/g, '\\$&')) }),
    ).toBeVisible({
      timeout: 1_000,
    });
  }).toPass({ timeout: 60_000 });
  await page.getByText(/Wie gesucht wurde/).click();
  await expect(page.getByText('Suche')).toBeVisible();
});

test('that Andy should propose to create something and apply it only after the confirmation', async ({
  page,
  isMobile,
}, testInfo) => {
  // given
  const marker = `[e2e-ask-propose-${testInfo.project.name}-${String(Date.now())}]`;
  await signIn(page);
  await openNavigation(page, isMobile);
  await page.getByRole('link', { name: 'Fragen', exact: true }).click();
  await page.getByRole('group', { name: 'Lebensbereich der Frage' }).getByRole('button', { name: 'Privat' }).click();

  // when
  await page.getByRole('textbox', { name: 'Frage' }).fill(`Remind me ${marker}`);
  await page.getByRole('button', { name: 'Fragen', exact: true }).click();
  const card = page.getByRole('group', { name: 'Andy schlägt vor, etwas anzulegen:' });
  await expect(card).toBeVisible();
  await expect(card.getByLabel('Eingabe')).toHaveValue(new RegExp(marker.replace(/[[\]]/g, '\\$&')));
  await card.getByRole('button', { name: 'Übernehmen' }).click();

  // then: the text went to the analysis like the quick input, so the task appears in the list of tasks
  await expect(card.getByRole('link', { name: 'Ansehen' })).toBeVisible();
  await openNavigation(page, isMobile);
  await page.getByRole('link', { name: 'Aufgaben' }).click();
  await expect(await findEntry(page, marker)).toBeVisible({ timeout: 60_000 });
});
