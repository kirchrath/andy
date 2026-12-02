import type { Client } from 'openapi-fetch';

import { createAuthorizedClient, type TokenSource } from '../shared';
import type { paths } from './schema';

export type AndyShoppingClient = Client<paths>;

export function createAndyShoppingClient(baseUrl: string, tokenSource: TokenSource): AndyShoppingClient {
  return createAuthorizedClient<paths>(baseUrl, tokenSource);
}
