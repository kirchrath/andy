import { createPushConnector, type PushConnector, type TokenSource } from '../shared';
import type { AlertChangedDto } from './types';

/** Topic of the push messages of andy-alert (see andy-alert/README.md). */
export const ALERTS_TOPIC = '/topic/alerts';

export type AndyAlertPushConnector = PushConnector<AlertChangedDto>;

export function createAndyAlertPushConnector(baseUrl: string, tokenSource: TokenSource): AndyAlertPushConnector {
  return createPushConnector<AlertChangedDto>(baseUrl, ALERTS_TOPIC, tokenSource);
}
