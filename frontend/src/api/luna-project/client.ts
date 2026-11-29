import type { Client } from 'openapi-fetch';

import { createAuthorizedClient, type TokenSource } from '../shared';
import type { paths } from './schema';

export type LunaProjectClient = Client<paths>;

export function createLunaProjectClient(baseUrl: string, tokenSource: TokenSource): LunaProjectClient {
  return createAuthorizedClient<paths>(baseUrl, tokenSource);
}
