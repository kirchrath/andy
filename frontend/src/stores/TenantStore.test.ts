import { describe, expect, it } from 'vitest';

import { fakeAndyClient, TENANTS } from '../test';
import { TenantStore } from './TenantStore';

describe('TenantStore', () => {
  it('that loading should result into the tenants of the user', async () => {
    // given
    const andy = fakeAndyClient();
    const store = new TenantStore(andy.client);

    // when
    const loading = store.load();
    const stateWhileLoading = store.loadState;
    await loading;

    // then
    expect(stateWhileLoading).toBe('loading');
    expect(andy.GET).toHaveBeenCalledWith('/tenants');
    expect(store.tenants).toEqual(TENANTS);
    expect(store.loadState).toBe('loaded');
  });

  it('that finding a tenant should result into the tenant with the id or nothing', async () => {
    // given
    const store = new TenantStore(fakeAndyClient().client);
    await store.load();

    // when
    const found = store.find('tenant-2');
    const unknown = store.find('tenant-9');

    // then
    expect(found?.name).toBe('Work');
    expect(unknown).toBeUndefined();
  });

  it('that an answer without data should result into a failed load', async () => {
    // given
    const store = new TenantStore(fakeAndyClient(null).client);

    // when
    await store.load();

    // then
    expect(store.loadState).toBe('failed');
    expect(store.tenants).toEqual([]);
  });

  it('that a failing request should result into a failed load', async () => {
    // given
    const andy = fakeAndyClient();
    andy.GET.mockRejectedValueOnce(new Error('offline'));
    const store = new TenantStore(andy.client);

    // when
    await store.load();

    // then
    expect(store.loadState).toBe('failed');
  });
});
