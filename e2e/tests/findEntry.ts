import { expect, type Locator, type Page } from '@playwright/test';

/**
 * The entry of a list that contains the marker. The lists show 20 entries at first and the oldest ones come first, so
 * the entry of a test is not always on the first page once many tests have created tasks: more entries are loaded
 * until it is visible.
 */
export async function findEntry(page: Page, marker: string): Promise<Locator> {
  const entry = page.getByRole('listitem').filter({ hasText: marker });
  const more = page.getByRole('button', { name: 'Mehr laden' });
  await expect(async () => {
    if (!(await entry.isVisible()) && (await more.isVisible())) {
      // Clicked by script: on phones the sticky header hides the button while Playwright scrolls to it.
      await more.dispatchEvent('click');
    }
    await expect(entry).toBeVisible({ timeout: 1000 });
  }).toPass({ timeout: 15_000 });
  return entry;
}

/** Opens the details of a list entry; clicked by script, because on phones long lists move while Playwright clicks. */
export async function openEntry(entry: Locator): Promise<void> {
  await entry.getByRole('link').dispatchEvent('click');
}

/** Loads all pages of a list, e.g. before entries are counted. */
export async function loadAllEntries(page: Page): Promise<void> {
  const more = page.getByRole('button', { name: 'Mehr laden' });
  await expect(async () => {
    if (await more.isVisible()) {
      await more.dispatchEvent('click');
    }
    await expect(more).toBeHidden({ timeout: 1000 });
  }).toPass({ timeout: 20_000 });
}
