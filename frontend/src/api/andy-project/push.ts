import { createPushConnector, type PushConnector, type TokenSource } from '../shared';
import type { ProjectChangedDto } from './types';

/** Topic of the push messages of andy-project (see andy-project/README.md). */
export const PROJECTS_TOPIC = '/topic/projects';

export type AndyProjectPushConnector = PushConnector<ProjectChangedDto>;

export function createAndyProjectPushConnector(baseUrl: string, tokenSource: TokenSource): AndyProjectPushConnector {
  return createPushConnector<ProjectChangedDto>(baseUrl, PROJECTS_TOPIC, tokenSource);
}
