import type { Client } from 'openapi-fetch';

import { createAuthorizedClient, type TokenSource } from '../shared';
import type { paths } from './schema';

/** The client of the service `andy`; every path of a tenant starts with `/t/{tenantId}`. */
export type AndyClient = Client<paths>;

export function createAndyClient(baseUrl: string, tokenSource: TokenSource): AndyClient {
  return createAuthorizedClient<paths>(baseUrl, tokenSource);
}
