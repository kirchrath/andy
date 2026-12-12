import { describe, expect, it } from 'vitest';

import { fakeAndyAdminClient, respond, type Answer, TENANT, TENANT_ID, withStatus } from '../test';
import { TenantStore } from './TenantStore';

const CHANGES = { name: 'Family Example 2', maxFileSizeBytes: 1024, ollamaAllowed: false };

async function loadedStore(andyAdmin = fakeAndyAdminClient()) {
  const store = new TenantStore(andyAdmin.client);
  await store.load(TENANT_ID);
  return { store, andyAdmin };
}

describe('TenantStore', () => {
  it('that loading a tenant should result into the loaded tenant', async () => {
    // given
    const andyAdmin = fakeAndyAdminClient();
    const store = new TenantStore(andyAdmin.client);

    // when
    const loading = store.load(TENANT_ID);
    const stateWhileLoading = store.loadState;
    await loading;

    // then
    expect(stateWhileLoading).toBe('loading');
    expect(andyAdmin.GET).toHaveBeenCalledWith('/tenants/{id}', { params: { path: { id: TENANT_ID } } });
    expect(store.id).toBe(TENANT_ID);
    expect(store.tenant).toEqual(TENANT);
    expect(store.loadState).toBe('loaded');
  });

  it.each([
    [404, 'notFound'],
    [500, 'failed'],
  ] as const)('that the answer %i should result into %s', async (status, loadState) => {
    // given
    const andyAdmin = fakeAndyAdminClient();
    andyAdmin.GET.mockReturnValueOnce(respond(null, status));

    // when
    const { store } = await loadedStore(andyAdmin);

    // then
    expect(store.tenant).toBeNull();
    expect(store.loadState).toBe(loadState);
  });

  it('that an unreachable server should result into failed', async () => {
    // given
    const andyAdmin = fakeAndyAdminClient();
    andyAdmin.GET.mockRejectedValueOnce(new Error('offline'));

    // when
    const { store } = await loadedStore(andyAdmin);

    // then
    expect(store.loadState).toBe('failed');
  });

  it('that answers for a tenant that is not shown anymore should result into the shown tenant only', async () => {
    // given
    const andyAdmin = fakeAndyAdminClient();
    let answerFirst: (value: Answer) => void = () => undefined;
    let failSecond: (reason: unknown) => void = () => undefined;
    andyAdmin.GET.mockReturnValueOnce(
      new Promise((resolve) => {
        answerFirst = resolve;
      }),
    ).mockReturnValueOnce(
      new Promise((_, reject) => {
        failSecond = reject;
      }),
    );
    const store = new TenantStore(andyAdmin.client);

    // when
    const first = store.load('first');
    const second = store.load('second');
    await store.load(TENANT_ID);
    answerFirst({ data: withStatus('FAILED'), error: undefined, response: new Response() });
    failSecond(new Error('offline'));
    await first;
    await second;

    // then
    expect(store.tenant).toEqual(TENANT);
    expect(store.loadState).toBe('loaded');
  });

  it('that reloading should result into the tenant loaded again, without a tenant into nothing', async () => {
    // given
    const empty = fakeAndyAdminClient();
    const emptyStore = new TenantStore(empty.client);
    const { store, andyAdmin } = await loadedStore();

    // when
    await emptyStore.reload();
    await store.reload();

    // then
    expect(empty.GET).not.toHaveBeenCalled();
    expect(andyAdmin.GET).toHaveBeenCalledTimes(2);
  });

  it('that saving should result into the changes sent with the loaded version and the saved tenant', async () => {
    // given
    const saved = withStatus('ACTIVE');
    const { store, andyAdmin } = await loadedStore();
    andyAdmin.PUT.mockReturnValueOnce(respond(saved));

    // when
    const saving = store.save(CHANGES);
    const savingWhileSaving = store.saving;
    const result = await saving;

    // then
    expect(savingWhileSaving).toBe(true);
    expect(andyAdmin.PUT).toHaveBeenCalledWith('/tenants/{id}', {
      params: { path: { id: TENANT_ID } },
      body: { ...CHANGES, version: TENANT.audit.version },
    });
    expect(result).toBe(true);
    expect(store.tenant).toEqual(saved);
    expect(store.saving).toBe(false);
  });

  it.each([
    [409, 'conflict'],
    [400, 'invalid'],
    [500, 'failed'],
  ] as const)('that saving with the answer %i should result into %s', async (status, saveError) => {
    // given
    const { store, andyAdmin } = await loadedStore();
    andyAdmin.PUT.mockReturnValueOnce(respond(null, status));

    // when
    const result = await store.save(CHANGES);

    // then
    expect(result).toBe(false);
    expect(store.saveError).toBe(saveError);
  });

  it('that saving to an unreachable server should result into failed', async () => {
    // given
    const { store, andyAdmin } = await loadedStore();
    andyAdmin.PUT.mockRejectedValueOnce(new Error('offline'));

    // when
    const result = await store.save(CHANGES);

    // then
    expect(result).toBe(false);
    expect(store.saveError).toBe('failed');
  });

  it('that saving without a tenant should result into nothing sent', async () => {
    // given
    const andyAdmin = fakeAndyAdminClient();
    const store = new TenantStore(andyAdmin.client);

    // when
    const result = await store.save(CHANGES);

    // then
    expect(result).toBe(false);
    expect(andyAdmin.PUT).not.toHaveBeenCalled();
  });

  it.each([
    ['lock', '/tenants/{id}/lock'],
    ['unlock', '/tenants/{id}/unlock'],
    ['request-deletion', '/tenants/{id}/request-deletion'],
    ['delete-now', '/tenants/{id}/delete-now'],
    ['retry', '/tenants/{id}/retry'],
  ] as const)('that the action %s should result into a call of %s and the changed tenant', async (action, path) => {
    // given
    const changed = withStatus('LOCKED');
    const { store, andyAdmin } = await loadedStore();
    andyAdmin.POST.mockReturnValueOnce(respond(changed));

    // when
    const running = store.run(action);
    const runningAction = store.runningAction;
    await running;

    // then
    expect(runningAction).toBe(action);
    expect(andyAdmin.POST).toHaveBeenCalledWith(path, { params: { path: { id: TENANT_ID } } });
    expect(store.tenant).toEqual(changed);
    expect(store.runningAction).toBeNull();
  });

  it.each([
    [409, 'conflict'],
    [500, 'failed'],
  ] as const)('that an action with the answer %i should result into %s', async (status, actionError) => {
    // given
    const { store, andyAdmin } = await loadedStore();
    andyAdmin.POST.mockReturnValueOnce(respond(null, status));

    // when
    await store.run('lock');

    // then
    expect(store.actionError).toBe(actionError);
    expect(store.tenant).toEqual(TENANT);
  });

  it('that an action on an unreachable server should result into failed', async () => {
    // given
    const { store, andyAdmin } = await loadedStore();
    andyAdmin.POST.mockRejectedValueOnce(new Error('offline'));

    // when
    await store.run('lock');

    // then
    expect(store.actionError).toBe('failed');
  });

  it('that an action without a tenant should result into nothing sent', async () => {
    // given
    const andyAdmin = fakeAndyAdminClient();
    const store = new TenantStore(andyAdmin.client);

    // when
    await store.run('lock');

    // then
    expect(andyAdmin.POST).not.toHaveBeenCalled();
  });
});
