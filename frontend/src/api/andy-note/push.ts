import { createPushConnector, type PushConnector, type TokenSource } from '../shared';
import type { NoteChangedDto } from './types';

/** Topic of the push messages of andy-note (see andy-note/README.md). */
export const NOTES_TOPIC = '/topic/notes';

export type AndyNotePushConnector = PushConnector<NoteChangedDto>;

export function createAndyNotePushConnector(baseUrl: string, tokenSource: TokenSource): AndyNotePushConnector {
  return createPushConnector<NoteChangedDto>(baseUrl, NOTES_TOPIC, tokenSource);
}
