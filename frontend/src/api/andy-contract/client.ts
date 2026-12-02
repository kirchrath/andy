import type { Client } from 'openapi-fetch';

import { createAuthorizedClient, type TokenSource } from '../shared';
import type { paths } from './schema';

export type AndyContractClient = Client<paths>;

export function createAndyContractClient(baseUrl: string, tokenSource: TokenSource): AndyContractClient {
  return createAuthorizedClient<paths>(baseUrl, tokenSource);
}
