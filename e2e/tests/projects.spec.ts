import { expect, test, type Page } from '@playwright/test';

import { openNavigation, signIn } from './signIn.ts';
import { submitInput } from './submitInput.ts';

async function openArea(page: Page, isMobile: boolean, name: string, heading = name): Promise<void> {
  await openNavigation(page, isMobile);
  await page.getByRole('link', { name, exact: true }).click();
  await expect(page.getByRole('heading', { level: 1, name: heading })).toBeVisible();
}

test('that a manually created project should result into a project that the input and its task use', async ({
  page,
  isMobile,
}, testInfo) => {
  // given
  const marker = `[e2e-project-${testInfo.project.name}-${String(Date.now())}]`;
  const projectName = `Move ${marker}`;
  await signIn(page);
  await openArea(page, isMobile, 'Projekte');

  // when
  await page.getByRole('link', { name: 'Neues Projekt' }).click();
  await page.getByLabel('Name').fill(projectName);
  await page.getByLabel('Beschreibung (optional)').fill('Flat in Cologne');
  await page.getByRole('button', { name: 'Anlegen' }).click();

  // then
  await expect(page.getByRole('heading', { level: 1, name: projectName })).toBeVisible();
  await expect(page.getByText('Aktiv', { exact: true })).toBeVisible();
  await expect(page.getByText('Noch keine Elemente in diesem Projekt.')).toBeVisible();

  // when
  await openArea(page, isMobile, 'Schnelleingabe', 'Was steht an?');
  await page.getByRole('combobox', { name: 'Projekt (optional)' }).selectOption({ label: projectName });
  await page.getByRole('textbox', { name: 'Eingabe' }).fill(`Order boxes ${marker}`);
  await page.getByRole('button', { name: 'Absenden' }).click();
  await openArea(page, isMobile, 'Aufgaben');

  // then
  // The task appears through the push signal of luna-task; the manually chosen project wins over the AI.
  const task = page.getByRole('listitem').filter({ hasText: marker });
  await expect(task).toBeVisible();
  await expect(task.getByText(projectName)).toBeVisible();

  // when
  await page.getByRole('combobox', { name: 'Projekt' }).selectOption({ label: projectName });

  // then
  await expect(task).toBeVisible();

  // when
  await openArea(page, isMobile, 'Projekte');
  await page.getByRole('link', { name: projectName }).click();

  // then
  await expect(page.getByRole('heading', { level: 3, name: 'Aufgaben (1)' })).toBeVisible();
  await expect(page.getByRole('link', { name: new RegExp(marker.replace(/[[\]]/g, '\\$&')) })).toBeVisible();
});

test('that a proposal of the AI should result into a project that can be confirmed or rejected', async ({
  page,
  isMobile,
}, testInfo) => {
  // given
  const stamp = `${testInfo.project.name}-${String(Date.now())}`;
  const confirmed = `[e2e-propose-ok-${stamp}]`;
  const rejected = `[e2e-propose-no-${stamp}]`;
  await signIn(page);
  await submitInput(page, `Plan the website relaunch ${confirmed}`);
  await submitInput(page, `Think about a garden shed ${rejected}`);
  await openArea(page, isMobile, 'Projekte');

  // when
  await page.getByRole('button', { name: 'Vorgeschlagen' }).click();

  // then
  const confirmedProject = page.getByRole('listitem').filter({ hasText: confirmed });
  const rejectedProject = page.getByRole('listitem').filter({ hasText: rejected });
  await expect(confirmedProject).toBeVisible();
  await expect(rejectedProject).toBeVisible();

  // when
  await confirmedProject.getByRole('button', { name: 'Bestätigen' }).click();
  await rejectedProject.getByRole('button', { name: 'Ablehnen' }).click();

  // then
  await expect(confirmedProject).toBeHidden();
  await expect(rejectedProject).toBeHidden();

  // when
  await page.getByRole('button', { name: 'Aktiv' }).click();

  // then
  await expect(page.getByRole('listitem').filter({ hasText: confirmed })).toBeVisible();
  await expect(page.getByRole('listitem').filter({ hasText: rejected })).toHaveCount(0);

  // when
  await openArea(page, isMobile, 'Aufgaben');

  // then
  const confirmedTask = page.getByRole('listitem').filter({ hasText: `E2E task (personal-stub) ${confirmed}` });
  const rejectedTask = page.getByRole('listitem').filter({ hasText: `E2E task (personal-stub) ${rejected}` });
  await expect(confirmedTask.getByText(`E2E project ${confirmed}`)).toBeVisible();
  await expect(rejectedTask).toBeVisible();
  await expect(rejectedTask.getByText(`E2E project ${rejected}`)).toHaveCount(0);
});
