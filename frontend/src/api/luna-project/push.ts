import { createPushConnector, type PushConnector, type TokenSource } from '../shared';
import type { ProjectChangedDto } from './types';

/** Topic of the push messages of luna-project (see luna-project/README.md). */
export const PROJECTS_TOPIC = '/topic/projects';

export type LunaProjectPushConnector = PushConnector<ProjectChangedDto>;

export function createLunaProjectPushConnector(baseUrl: string, tokenSource: TokenSource): LunaProjectPushConnector {
  return createPushConnector<ProjectChangedDto>(baseUrl, PROJECTS_TOPIC, tokenSource);
}
