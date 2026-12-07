import type { TenantStatusDto } from '../api';

export const TENANT_ACTIONS = ['lock', 'unlock', 'request-deletion', 'delete-now', 'retry'] as const;
export type TenantAction = (typeof TENANT_ACTIONS)[number];

/** The states in which andy-admin allows an action (andy-admin/AGENTS.md); in all others it answers 409. */
const ALLOWED: Record<TenantAction, readonly TenantStatusDto[]> = {
  lock: ['ACTIVE'],
  unlock: ['LOCKED', 'DELETION_REQUESTED'],
  'request-deletion': ['ACTIVE', 'LOCKED', 'FAILED'],
  'delete-now': ['DELETION_REQUESTED'],
  retry: ['FAILED'],
};

const NOT_EDITABLE: readonly TenantStatusDto[] = ['DELETING', 'DELETED'];

export function actionsFor(status: TenantStatusDto): TenantAction[] {
  return TENANT_ACTIONS.filter((action) => ALLOWED[action].includes(status));
}

export function isEditable(status: TenantStatusDto): boolean {
  return !NOT_EDITABLE.includes(status);
}
