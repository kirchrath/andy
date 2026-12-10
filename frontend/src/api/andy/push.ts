import { createPushConnector, type PushConnector, type TokenSource } from '../shared';
import type { ChangedDto } from './types';

/** The paths below `/topic/tenants/{tenantId}` the module signal their changes on (`app.push.paths` in andy). */
export const PUSH_PATHS = {
  tasks: 'tasks',
  notes: 'notes',
  appointments: 'appointments',
  projects: 'projects',
  inputs: 'inputs',
  shopping: 'shopping',
  contracts: 'contracts',
  invoices: 'invoices',
  notifications: 'notifications',
} as const;

export type PushPath = (typeof PUSH_PATHS)[keyof typeof PUSH_PATHS];

/** Topic of the signals of a tenant: `/topic/tenants/{tenantId}/{path}` (see andy/README.md). */
export function tenantTopic(tenantId: string, path: string): string {
  return `/topic/tenants/${tenantId}/${path}`;
}

/** Queue of the signals that are meant for the signed-in user only: `/user/queue/tenants/{tenantId}/{path}`. */
export function userTopic(tenantId: string, path: string): string {
  return `/user/queue/tenants/${tenantId}/${path}`;
}

export type AndyPushConnector = PushConnector<ChangedDto>;

/** The connector of the signals of one module of a tenant. */
export function createAndyPushConnector(
  baseUrl: string,
  tenantId: string,
  path: PushPath,
  tokenSource: TokenSource,
): AndyPushConnector {
  return createPushConnector<ChangedDto>(baseUrl, tenantTopic(tenantId, path), tokenSource);
}
