import { createPushConnector, type PushConnector, type TokenSource } from '../shared';

/** Topic of the signals of a tenant: `/topic/tenants/{tenantId}/{path}` (see andy/README.md). */
export function tenantTopic(tenantId: string, path: string): string {
  return `/topic/tenants/${tenantId}/${path}`;
}

/** Queue of the signals that are meant for the signed-in user only: `/user/queue/tenants/{tenantId}/{path}`. */
export function userTopic(tenantId: string, path: string): string {
  return `/user/queue/tenants/${tenantId}/${path}`;
}

export type AndyPushConnector<Signal> = PushConnector<Signal>;

export function createAndyPushConnector<Signal>(
  baseUrl: string,
  topic: string,
  tokenSource: TokenSource,
): AndyPushConnector<Signal> {
  return createPushConnector<Signal>(baseUrl, topic, tokenSource);
}
