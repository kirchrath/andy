import { describe, expect, it } from 'vitest';

import { fakeAndyAdminClient, respond, TENANT_ID } from '../test';
import { TenantCreateStore } from './TenantCreateStore';

const TENANT = { name: 'Family Example', ownerEmail: 'owner@example.test' };

describe('TenantCreateStore', () => {
  it('that creating a tenant should result into its id', async () => {
    // given
    const andyAdmin = fakeAndyAdminClient();
    const store = new TenantCreateStore(andyAdmin.client);

    // when
    const creating = store.create(TENANT);
    const savingWhileCreating = store.saving;
    const id = await creating;

    // then
    expect(savingWhileCreating).toBe(true);
    expect(andyAdmin.POST).toHaveBeenCalledWith('/tenants', { body: TENANT });
    expect(id).toBe(TENANT_ID);
    expect(store.saving).toBe(false);
    expect(store.error).toBeNull();
  });

  it.each([
    [400, 'invalid'],
    [409, 'conflict'],
    [500, 'failed'],
  ] as const)('that the answer %i should result into the error %s', async (status, error) => {
    // given
    const andyAdmin = fakeAndyAdminClient();
    andyAdmin.POST.mockReturnValueOnce(respond(null, status));
    const store = new TenantCreateStore(andyAdmin.client);

    // when
    const id = await store.create(TENANT);

    // then
    expect(id).toBeNull();
    expect(store.error).toBe(error);
  });

  it('that an unreachable server should result into failed and a reset into no error', async () => {
    // given
    const andyAdmin = fakeAndyAdminClient();
    andyAdmin.POST.mockRejectedValueOnce(new Error('offline'));
    const store = new TenantCreateStore(andyAdmin.client);

    // when
    const id = await store.create(TENANT);
    const error = store.error;
    store.reset();

    // then
    expect(id).toBeNull();
    expect(error).toBe('failed');
    expect(store.error).toBeNull();
  });
});
