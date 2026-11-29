import type { Client } from 'openapi-fetch';

import { createAuthorizedClient, type TokenSource } from '../shared';
import type { paths } from './schema';

export type AndyNoteClient = Client<paths>;

export function createAndyNoteClient(baseUrl: string, tokenSource: TokenSource): AndyNoteClient {
  return createAuthorizedClient<paths>(baseUrl, tokenSource);
}
