import { readFileSync } from 'node:fs';

import { expect, type Page } from '@playwright/test';

import { TENANT_FILE, TEST_USER } from '../environment/settings.ts';

export const KEYCLOAK_LOGIN = /\/auth\/realms\/andy\/protocol\/openid-connect\/auth/;

/** The path of a page in the test tenant, e.g. {@code tenantPath('/tasks')}. */
export function tenantPath(path = ''): string {
  return `/t/${readFileSync(TENANT_FILE, 'utf8')}${path}`;
}

/** Opens a page of the test tenant, signs in at Keycloak and waits until Andy shows the requested page again. */
export async function signIn(page: Page, path = ''): Promise<void> {
  await page.goto(tenantPath(path));
  await page.waitForURL(KEYCLOAK_LOGIN);
  await page.locator('#username').fill(TEST_USER.username);
  await page.locator('#password').fill(TEST_USER.password);
  await page.locator('#kc-login').click();
  await expect(page.getByRole('button', { name: 'Benutzermenü' })).toBeVisible();
}

/** On small screens the navigation is an overlay that has to be opened first. */
export async function openNavigation(page: Page, isMobile: boolean): Promise<void> {
  if (isMobile) {
    await page.getByRole('button', { name: 'Navigation öffnen' }).click();
  }
}
