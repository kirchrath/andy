import type { Client } from 'openapi-fetch';

import { createAuthorizedClient, type TokenSource } from '../shared';
import type { paths } from './schema';

export type AndyTaskClient = Client<paths>;

export function createAndyTaskClient(baseUrl: string, tokenSource: TokenSource): AndyTaskClient {
  return createAuthorizedClient<paths>(baseUrl, tokenSource);
}
