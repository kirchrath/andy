import { readFileSync } from 'node:fs';

import { expect, type Page } from '@playwright/test';

import { BASE_URL, CLIENT_ID, REALM, TENANT_FILE } from '../environment/settings.ts';

const OIDC_USER_KEY = `oidc.user:${BASE_URL}/auth/realms/${REALM}:${CLIENT_ID}`;

/** Submits an input to andy with the token of the signed in user, without leaving the page. */
export async function submitInput(page: Page, text: string): Promise<void> {
  const tenantId = readFileSync(TENANT_FILE, 'utf8');
  const status = await page.evaluate(
    async ({ key, tenant, body }) => {
      const user = JSON.parse(sessionStorage.getItem(key) ?? '{}') as { access_token?: string };
      const response = await fetch(`/api/andy/t/${tenant}/inputs`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${user.access_token ?? ''}` },
        body: JSON.stringify(body),
      });
      return response.status;
    },
    { key: OIDC_USER_KEY, tenant: tenantId, body: { text } },
  );
  expect(status).toBe(202);
}
