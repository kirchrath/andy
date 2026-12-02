import type { Client } from 'openapi-fetch';

import { createAuthorizedClient, type TokenSource } from '../shared';
import type { paths } from './schema';

export type AndyAskClient = Client<paths>;

export function createAndyAskClient(baseUrl: string, tokenSource: TokenSource): AndyAskClient {
  return createAuthorizedClient<paths>(baseUrl, tokenSource);
}
