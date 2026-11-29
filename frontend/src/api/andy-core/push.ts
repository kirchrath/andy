import { createPushConnector, type PushConnector, type TokenSource } from '../shared';
import type { InboundEventChangedDto } from './types';

/** Topic of the push messages of andy-core (see andy-core/README.md). */
export const INBOUND_EVENTS_TOPIC = '/topic/inbound-events';

export type AndyCorePushConnector = PushConnector<InboundEventChangedDto>;

export function createAndyCorePushConnector(baseUrl: string, tokenSource: TokenSource): AndyCorePushConnector {
  return createPushConnector<InboundEventChangedDto>(baseUrl, INBOUND_EVENTS_TOPIC, tokenSource);
}
