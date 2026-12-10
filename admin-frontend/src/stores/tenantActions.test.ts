import { describe, expect, it } from 'vitest';

import { actionsFor, isEditable } from './tenantActions';

describe('tenantActions', () => {
  it.each([
    ['PROVISIONING', []],
    ['ACTIVE', ['lock', 'request-deletion']],
    ['FAILED', ['request-deletion', 'retry']],
    ['LOCKED', ['unlock', 'request-deletion']],
    ['DELETION_REQUESTED', ['unlock', 'delete-now']],
    ['DELETING', []],
    ['DELETED', []],
  ] as const)('that the status %s should result into the actions %j', (status, actions) => {
    // when / then
    expect(actionsFor(status)).toEqual(actions);
  });

  it('that a deleting or deleted tenant should result into not editable, all others into editable', () => {
    // when / then
    expect(isEditable('DELETING')).toBe(false);
    expect(isEditable('DELETED')).toBe(false);
    expect(isEditable('PROVISIONING')).toBe(true);
    expect(isEditable('DELETION_REQUESTED')).toBe(true);
  });
});
