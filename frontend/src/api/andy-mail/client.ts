import type { Client } from 'openapi-fetch';

import { createAuthorizedClient, type TokenSource } from '../shared';
import type { paths } from './schema';

export type AndyMailClient = Client<paths>;

export function createAndyMailClient(baseUrl: string, tokenSource: TokenSource): AndyMailClient {
  return createAuthorizedClient<paths>(baseUrl, tokenSource);
}
