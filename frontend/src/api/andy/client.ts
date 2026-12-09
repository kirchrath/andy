import type { Client } from 'openapi-fetch';

import { createAuthorizedClient, type TokenSource } from '../shared';
import type { paths as localPaths } from './localSchema';
import type { paths } from './schema';

/** The client of the service `andy`; every path of a tenant starts with `/t/{tenantId}`. */
export type AndyClient = Client<paths>;

export function createAndyClient(baseUrl: string, tokenSource: TokenSource): AndyClient {
  return createAuthorizedClient<paths>(baseUrl, tokenSource);
}

/** The client for what only the local edition offers (the management of the tenants), typed by `openapi-local.yaml`. */
export type AndyLocalClient = Client<localPaths>;

export function createAndyLocalClient(baseUrl: string, tokenSource: TokenSource): AndyLocalClient {
  return createAuthorizedClient<localPaths>(baseUrl, tokenSource);
}
