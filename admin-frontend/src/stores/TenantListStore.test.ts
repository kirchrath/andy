import { describe, expect, it } from 'vitest';

import { fakeAndyAdminClient, respond, type Answer, TENANT_ITEM } from '../test';
import { TENANT_PAGE_SIZE, TenantListStore } from './TenantListStore';

describe('TenantListStore', () => {
  it('that loading a page should result into its tenants and the page counts', async () => {
    // given
    const andyAdmin = fakeAndyAdminClient({ items: [TENANT_ITEM], totalPages: 3, totalCount: 41 });
    const store = new TenantListStore(andyAdmin.client);

    // when
    const loading = store.load(1);
    const stateWhileLoading = store.loadState;
    await loading;

    // then
    expect(stateWhileLoading).toBe('loading');
    expect(andyAdmin.GET).toHaveBeenCalledWith('/tenants', { params: { query: { page: 1, size: TENANT_PAGE_SIZE } } });
    expect(store.items).toEqual([TENANT_ITEM]);
    expect(store.page).toBe(1);
    expect(store.totalPages).toBe(3);
    expect(store.totalCount).toBe(41);
    expect(store.loadState).toBe('loaded');
    expect(store.hasPrevious).toBe(true);
    expect(store.hasNext).toBe(true);
  });

  it('that loading without a page should result into the current page again', async () => {
    // given
    const andyAdmin = fakeAndyAdminClient();
    const store = new TenantListStore(andyAdmin.client);

    // when
    await store.load();

    // then
    expect(store.page).toBe(0);
    expect(store.hasPrevious).toBe(false);
    expect(store.hasNext).toBe(false);
  });

  it('that a failed answer should result into failed', async () => {
    // given
    const andyAdmin = fakeAndyAdminClient();
    andyAdmin.GET.mockReturnValueOnce(respond(null, 500));
    const store = new TenantListStore(andyAdmin.client);

    // when
    await store.load(0);

    // then
    expect(store.loadState).toBe('failed');
  });

  it('that an unreachable server should result into failed', async () => {
    // given
    const andyAdmin = fakeAndyAdminClient();
    andyAdmin.GET.mockRejectedValueOnce(new Error('offline'));
    const store = new TenantListStore(andyAdmin.client);

    // when
    await store.load(0);

    // then
    expect(store.loadState).toBe('failed');
  });

  it('that answers to older requests should result into the answer of the newest request only', async () => {
    // given
    const andyAdmin = fakeAndyAdminClient();
    let answerFirst: (value: Answer) => void = () => undefined;
    let failFirst: (reason: unknown) => void = () => undefined;
    andyAdmin.GET.mockReturnValueOnce(
      new Promise((resolve) => {
        answerFirst = resolve;
      }),
    ).mockReturnValueOnce(
      new Promise((_, reject) => {
        failFirst = reject;
      }),
    );
    const store = new TenantListStore(andyAdmin.client);

    // when
    const first = store.load(5);
    const second = store.load(6);
    const third = store.load(0);
    await third;
    answerFirst({ data: { items: [], totalPages: 9, totalCount: 0 }, error: undefined, response: new Response() });
    failFirst(new Error('offline'));
    await first;
    await second;

    // then
    expect(store.page).toBe(0);
    expect(store.totalPages).toBe(1);
    expect(store.loadState).toBe('loaded');
  });
});
