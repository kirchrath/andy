import type { Client } from 'openapi-fetch';

import { createAuthorizedClient, type TokenSource } from '../shared';
import type { paths } from './schema';

export type AndyProjectClient = Client<paths>;

export function createAndyProjectClient(baseUrl: string, tokenSource: TokenSource): AndyProjectClient {
  return createAuthorizedClient<paths>(baseUrl, tokenSource);
}
