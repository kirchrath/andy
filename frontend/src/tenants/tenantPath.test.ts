import { afterEach, describe, expect, it, vi } from 'vitest';

import { openTenant, tenantBasename, tenantIdFromPath } from './tenantPath';

const ID = '3f2b8a52-6d0e-4d3c-9d3a-0b6a7f7a9c11';

describe('tenantPath', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('that a path below a tenant should result into the id of the tenant', () => {
    // when
    const page = tenantIdFromPath(`/t/${ID}/tasks/1`);
    const root = tenantIdFromPath(`/t/${ID}`);

    // then
    expect(page).toBe(ID);
    expect(root).toBe(ID);
  });

  it('that a path outside a tenant should result into no tenant', () => {
    // when
    const root = tenantIdFromPath('/');
    const page = tenantIdFromPath('/tasks');
    const other = tenantIdFromPath('/tasks/t/1');

    // then
    expect(root).toBeNull();
    expect(page).toBeNull();
    expect(other).toBeNull();
  });

  it('that the base of a tenant should result into its path', () => {
    // when
    const basename = tenantBasename(ID);

    // then
    expect(basename).toBe(`/t/${ID}`);
  });

  it('that opening a tenant should result into navigating to its start page', () => {
    // given
    const assign = vi.fn();
    vi.stubGlobal('location', { assign });

    // when
    openTenant(ID);

    // then
    expect(assign).toHaveBeenCalledWith(`/t/${ID}/`);
  });
});
