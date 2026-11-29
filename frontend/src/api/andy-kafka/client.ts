import type { Client } from 'openapi-fetch';

import { createAuthorizedClient, type TokenSource } from '../shared';
import type { paths } from './schema';

export type AndyKafkaClient = Client<paths>;

export function createAndyKafkaClient(baseUrl: string, tokenSource: TokenSource): AndyKafkaClient {
  return createAuthorizedClient<paths>(baseUrl, tokenSource);
}
