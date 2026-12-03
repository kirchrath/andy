import type { Client } from 'openapi-fetch';

import { createAuthorizedClient, type TokenSource } from '../shared';
import type { paths } from './schema';

export type AndyInvoiceClient = Client<paths>;

export function createAndyInvoiceClient(baseUrl: string, tokenSource: TokenSource): AndyInvoiceClient {
  return createAuthorizedClient<paths>(baseUrl, tokenSource);
}
