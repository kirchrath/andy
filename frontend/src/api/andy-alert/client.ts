import type { Client } from 'openapi-fetch';

import { createAuthorizedClient, type TokenSource } from '../shared';
import type { paths } from './schema';

export type AndyAlertClient = Client<paths>;

export function createAndyAlertClient(baseUrl: string, tokenSource: TokenSource): AndyAlertClient {
  return createAuthorizedClient<paths>(baseUrl, tokenSource);
}
