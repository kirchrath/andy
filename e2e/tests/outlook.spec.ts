import { writeFileSync } from 'node:fs';
import { join } from 'node:path';

import { expect, test } from '@playwright/test';

import { OUTLOOK_INBOX } from '../environment/settings.ts';
import { signIn } from './signIn.ts';

test('that an email file of the Outlook plugin should result into an analyzed input with the email in the recent inputs', async ({
  page,
}, testInfo) => {
  // given
  const marker = `[e2e-outlook-${testInfo.project.name}-${String(Date.now())}]`;
  await signIn(page);
  const list = page.getByRole('region', { name: 'Letzte Eingaben' });
  await expect(list).toBeVisible();

  // when
  writeFileSync(
    join(OUTLOOK_INBOX, `${marker}.txt`),
    [
      `Message-Id: <${marker}@outlook.test>`,
      'From: Power company <billing@power.test>',
      'To: andy@andy.test',
      `Subject: Invoice ${marker}`,
      'Date: 2026-11-28T09:30:00+01:00',
      '',
      'Please pay 42 EUR by Friday.',
    ].join('\n'),
  );

  // then
  const input = list.getByRole('listitem').filter({ hasText: marker });
  await expect(input).toBeVisible({ timeout: 30_000 });
  await expect(input.getByText('Power company <billing@power.test>')).toBeVisible();
  await expect(input.getByRole('img', { name: 'E-Mail' })).toBeVisible();
  // The directory of the test stack belongs to the personal area.
  await expect(input.getByRole('img', { name: 'Privat' })).toBeVisible();
  await expect(input.getByText('Analysiert')).toBeVisible();
});
