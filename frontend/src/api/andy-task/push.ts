import { createPushConnector, type PushConnector, type TokenSource } from '../shared';
import type { TaskChangedDto } from './types';

/** Topic of the push messages of andy-task (see andy-task/README.md). */
export const TASKS_TOPIC = '/topic/tasks';

export type AndyTaskPushConnector = PushConnector<TaskChangedDto>;

export function createAndyTaskPushConnector(baseUrl: string, tokenSource: TokenSource): AndyTaskPushConnector {
  return createPushConnector<TaskChangedDto>(baseUrl, TASKS_TOPIC, tokenSource);
}
