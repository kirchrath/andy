import type { Client } from 'openapi-fetch';

import { createAuthorizedClient, type TokenSource } from '../shared';
import type { paths } from './schema';

export type AndyAppointmentClient = Client<paths>;

export function createAndyAppointmentClient(baseUrl: string, tokenSource: TokenSource): AndyAppointmentClient {
  return createAuthorizedClient<paths>(baseUrl, tokenSource);
}
