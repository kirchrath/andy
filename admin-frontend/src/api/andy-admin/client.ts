import type { Client } from 'openapi-fetch';

import { createAuthorizedClient, type TokenSource } from '../shared';
import type { paths } from './schema';

export type AndyAdminClient = Client<paths>;

export function createAndyAdminClient(baseUrl: string, tokenSource: TokenSource): AndyAdminClient {
  return createAuthorizedClient<paths>(baseUrl, tokenSource);
}
