import type { Client } from 'openapi-fetch';

import { createAuthorizedClient, type TokenSource } from '../shared';
import type { paths } from './schema';

export type AndyCoreClient = Client<paths>;

export function createAndyCoreClient(baseUrl: string, tokenSource: TokenSource): AndyCoreClient {
  return createAuthorizedClient<paths>(baseUrl, tokenSource);
}
