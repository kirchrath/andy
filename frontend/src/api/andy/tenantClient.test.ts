import { describe, expect, it, vi } from 'vitest';

import { createAndyTenantClient } from './tenantClient';

const { createAuthorizedClient } = vi.hoisted(() => ({ createAuthorizedClient: vi.fn(() => ({})) }));

vi.mock('../shared', () => ({ createAuthorizedClient }));

describe('createAndyTenantClient', () => {
  it('that creating the client should result into an authorized client below the path of the tenant', () => {
    // given
    const tokenSource = { getUser: () => Promise.resolve(null) };

    // when
    createAndyTenantClient('http://localhost:7091', 'tenant-1', tokenSource);

    // then
    expect(createAuthorizedClient).toHaveBeenCalledWith('http://localhost:7091/t/tenant-1', tokenSource);
  });
});
