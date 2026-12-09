import { describe, expect, it, vi } from 'vitest';

import type { AndyLocalClient } from '../api';

import { fakeAndyClient, TENANTS } from '../test';
import { TenantStore } from './TenantStore';

function fakeLocalClient(status = 200) {
  const answer = () => Promise.resolve({ response: new Response(null, { status }) });
  const POST = vi.fn(answer);
  const PUT = vi.fn(answer);
  const DELETE = vi.fn(answer);
  return { POST, PUT, DELETE, client: { POST, PUT, DELETE } as unknown as AndyLocalClient };
}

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

  it('that a store without the local client should not be manageable and refuse every change', async () => {
    // given
    const store = new TenantStore(fakeAndyClient().client);

    // when
    const created = await store.create('Work');

    // then
    expect(store.manageable).toBe(false);
    expect(created).toBe(false);
    expect(store.manageError).toBeUndefined();
  });

  it('that creating, renaming and deleting should send the request and read the list again without a load state', async () => {
    // given
    const andy = fakeAndyClient();
    const local = fakeLocalClient();
    const store = new TenantStore(andy.client, local.client);
    await store.load();

    // when
    const created = store.create('Garden');
    const whileCreating = store.managing;
    const results = [await created, await store.rename('tenant-2', 'Job'), await store.remove('tenant-2')];

    // then
    expect(store.manageable).toBe(true);
    expect(whileCreating).toBe(true);
    expect(store.managing).toBe(false);
    expect(results).toEqual([true, true, true]);
    expect(local.POST).toHaveBeenCalledWith('/tenants', { body: { name: 'Garden' } });
    expect(local.PUT).toHaveBeenCalledWith('/tenants/{id}', {
      params: { path: { id: 'tenant-2' } },
      body: { name: 'Job' },
    });
    expect(local.DELETE).toHaveBeenCalledWith('/tenants/{id}', { params: { path: { id: 'tenant-2' } } });
    expect(andy.GET).toHaveBeenCalledTimes(4);
    expect(store.loadState).toBe('loaded');
    expect(store.manageError).toBeUndefined();
  });

  it('that a refused deletion of the last tenant should result into the error last', async () => {
    // given
    const store = new TenantStore(fakeAndyClient().client, fakeLocalClient(409).client);

    // when
    const removed = await store.remove('tenant-1');

    // then
    expect(removed).toBe(false);
    expect(store.manageError).toBe('last');
  });

  it('that another error status or a failing request should result into the error failed, and the next change should clear it', async () => {
    // given
    const local = fakeLocalClient(500);
    const store = new TenantStore(fakeAndyClient().client, local.client);

    // when
    const refused = await store.create('A');
    const errorAfterStatus = store.manageError;
    local.PUT.mockRejectedValueOnce(new Error('offline'));
    const failed = await store.rename('tenant-1', 'B');
    const errorAfterFailure = store.manageError;
    local.POST.mockResolvedValueOnce({ response: new Response(null, { status: 201 }) });
    const created = await store.create('C');

    // then
    expect([refused, failed, created]).toEqual([false, false, true]);
    expect(errorAfterStatus).toBe('failed');
    expect(errorAfterFailure).toBe('failed');
    expect(store.manageError).toBeUndefined();
  });

  it('that an unreadable list after a change should keep the tenants known so far', async () => {
    // given
    const andy = fakeAndyClient();
    const store = new TenantStore(andy.client, fakeLocalClient().client);
    await store.load();
    andy.GET.mockResolvedValueOnce({
      data: undefined,
      error: undefined,
      response: new Response(null, { status: 500 }),
    });

    // when
    const created = await store.create('A');

    // then
    expect(created).toBe(true);
    expect(store.tenants).toEqual(TENANTS);
  });
});
