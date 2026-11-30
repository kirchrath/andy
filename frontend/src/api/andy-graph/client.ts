import type { Client } from 'openapi-fetch';

import { createAuthorizedClient, type TokenSource } from '../shared';
import type { paths } from './schema';

export type AndyGraphClient = Client<paths>;

export function createAndyGraphClient(baseUrl: string, tokenSource: TokenSource): AndyGraphClient {
  return createAuthorizedClient<paths>(baseUrl, tokenSource);
}
