import type { SecretEntry } from './secrets.ts';

/** Hands one secret to its service through the gateway, as the services expect it (see andy-platform). */
export async function pushSecret(
  entry: SecretEntry,
  baseUrl: string,
  token: string,
  request: typeof fetch = fetch,
): Promise<boolean> {
  const response = await request(
    `${baseUrl}/api/andy-${entry.service}/settings/secrets/${encodeURIComponent(entry.name)}`,
    {
      method: 'PUT',
      headers: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({ value: entry.value }),
    },
  );
  return response.ok;
}

/** Hands all secrets over, e.g. after the start; a secret that cannot be handed over does not stop the others. */
export async function pushSecrets(
  entries: readonly SecretEntry[],
  baseUrl: string,
  token: string,
  request: typeof fetch = fetch,
): Promise<number> {
  let handedOver = 0;
  for (const entry of entries) {
    try {
      if (await pushSecret(entry, baseUrl, token, request)) {
        handedOver++;
      }
    } catch {
      // The service is not reachable; the next start tries again.
    }
  }
  return handedOver;
}
