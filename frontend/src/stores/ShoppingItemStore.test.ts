import { describe, expect, it } from 'vitest';

import type { ShoppingItemDto } from '../api';
import { fakeAndyShoppingClient, SHOPPING_ITEM } from '../test';
import { ShoppingItemStore } from './ShoppingItemStore';

type ShoppingItemResponse = Awaited<ReturnType<ReturnType<typeof fakeAndyShoppingClient>['PUT']>>;

const CHANGES = { name: 'Oat drink', quantity: 1 } as const;

function itemResponse(item: ShoppingItemDto): ShoppingItemResponse {
  return { data: item, error: undefined, response: new Response() };
}

function failedResponse(status: number): ShoppingItemResponse {
  return { data: undefined, error: undefined, response: new Response(null, { status }) };
}

function withVersion(version: number): ShoppingItemDto {
  return { ...SHOPPING_ITEM, audit: { ...SHOPPING_ITEM.audit, version } };
}

function createStore(andyShopping = fakeAndyShoppingClient()) {
  return { store: new ShoppingItemStore(andyShopping.client), andyShopping };
}

async function loadedStore(andyShopping = fakeAndyShoppingClient()) {
  const created = createStore(andyShopping);
  await created.store.load('item-1');
  return created;
}

describe('ShoppingItemStore', () => {
  it('that loading a item should result into the loaded item', async () => {
    // given
    const { store, andyShopping } = createStore();

    // when
    const loading = store.load('item-1');
    const stateWhileLoading = store.loadState;
    await loading;

    // then
    expect(stateWhileLoading).toBe('loading');
    expect(andyShopping.GET).toHaveBeenCalledWith('/shopping-items/{id}', { params: { path: { id: 'item-1' } } });
    expect(store.id).toBe('item-1');
    expect(store.item).toEqual(SHOPPING_ITEM);
    expect(store.loadState).toBe('loaded');
  });

  it('that loading an unknown item should result into not found', async () => {
    // given
    const { store } = createStore(fakeAndyShoppingClient(undefined, null));

    // when
    await store.load('unknown');

    // then
    expect(store.item).toBeNull();
    expect(store.loadState).toBe('notFound');
  });

  it('that a server error while loading should result into a failed load', async () => {
    // given
    const { store, andyShopping } = createStore();
    andyShopping.GET.mockResolvedValueOnce(failedResponse(500));

    // when
    await store.load('item-1');

    // then
    expect(store.loadState).toBe('failed');
  });

  it('that an unreachable backend while loading should result into a failed load', async () => {
    // given
    const { store, andyShopping } = createStore();
    andyShopping.GET.mockRejectedValueOnce(new Error('network down'));

    // when
    await store.load('item-1');

    // then
    expect(store.loadState).toBe('failed');
  });

  it('that loading another item should result into no item of the previous one meanwhile', async () => {
    // given
    const { store, andyShopping } = await loadedStore();
    let resolveSecond: (response: ShoppingItemResponse) => void = () => undefined;
    andyShopping.GET.mockReturnValueOnce(new Promise((resolve) => (resolveSecond = resolve)));

    // when
    const loading = store.load('item-2');
    const itemWhileLoading = store.item;
    resolveSecond(itemResponse(withVersion(7)));
    await loading;

    // then
    expect(itemWhileLoading).toBeNull();
    expect(store.item?.audit.version).toBe(7);
  });

  it('that a late answer for a previous item should result into the latest item only', async () => {
    // given
    const { store, andyShopping } = createStore();
    let resolveFirst: (response: ShoppingItemResponse) => void = () => undefined;
    let rejectOther: (error: Error) => void = () => undefined;
    andyShopping.GET.mockReturnValueOnce(new Promise((resolve) => (resolveFirst = resolve)))
      .mockReturnValueOnce(new Promise((_, reject) => (rejectOther = reject)))
      .mockResolvedValueOnce(itemResponse(withVersion(9)));
    const first = store.load('item-1');
    const other = store.load('item-2');
    await store.load('item-3');

    // when
    resolveFirst(itemResponse(withVersion(1)));
    rejectOther(new Error('network down'));
    await Promise.all([first, other]);

    // then
    expect(store.id).toBe('item-3');
    expect(store.item?.audit.version).toBe(9);
    expect(store.loadState).toBe('loaded');
  });

  it('that reloading should result into loading the current item again', async () => {
    // given
    const { store, andyShopping } = await loadedStore();

    // when
    await store.reload();

    // then
    expect(andyShopping.GET).toHaveBeenCalledTimes(2);
  });

  it('that reloading without item should result into no request', async () => {
    // given
    const { store, andyShopping } = createStore();

    // when
    await store.reload();

    // then
    expect(andyShopping.GET).not.toHaveBeenCalled();
  });

  it('that saving changes should result into an update with the loaded version', async () => {
    // given
    const { store, andyShopping } = await loadedStore();
    andyShopping.PUT.mockResolvedValueOnce(itemResponse(withVersion(4)));

    // when
    const saving = store.save(CHANGES);
    const savingWhileRunning = store.saving;
    const saved = await saving;

    // then
    expect(savingWhileRunning).toBe(true);
    expect(saved).toBe(true);
    expect(andyShopping.PUT).toHaveBeenCalledWith('/shopping-items/{id}', {
      params: { path: { id: 'item-1' } },
      body: { ...CHANGES, version: 3 },
    });
    expect(store.item?.audit.version).toBe(4);
    expect(store.saving).toBe(false);
    expect(store.saveError).toBeNull();
  });

  it.each([
    [409, 'conflict'],
    [400, 'invalid'],
    [500, 'failed'],
  ] as const)('that a status %i while saving should result into the save error %s', async (status, error) => {
    // given
    const { store, andyShopping } = await loadedStore();
    andyShopping.PUT.mockResolvedValueOnce(failedResponse(status));

    // when
    const saved = await store.save(CHANGES);

    // then
    expect(saved).toBe(false);
    expect(store.saveError).toBe(error);
    expect(store.item).toEqual(SHOPPING_ITEM);
  });

  it('that an unreachable backend while saving should result into a failed save', async () => {
    // given
    const { store, andyShopping } = await loadedStore();
    andyShopping.PUT.mockRejectedValueOnce(new Error('network down'));

    // when
    const saved = await store.save(CHANGES);

    // then
    expect(saved).toBe(false);
    expect(store.saveError).toBe('failed');
  });

  it('that saving without loaded item should result into no request', async () => {
    // given
    const { store, andyShopping } = createStore(fakeAndyShoppingClient(undefined, null));
    await store.load('unknown');

    // when
    const saved = await store.save(CHANGES);
    const savedWithoutId = await createStore(andyShopping).store.save(CHANGES);

    // then
    expect(saved).toBe(false);
    expect(savedWithoutId).toBe(false);
    expect(andyShopping.PUT).not.toHaveBeenCalled();
  });

  it('that completing should result into the completed item', async () => {
    // given
    const { store, andyShopping } = await loadedStore();
    const completed: ShoppingItemDto = { ...withVersion(4), data: { ...SHOPPING_ITEM.data, status: 'BOUGHT' } };
    andyShopping.POST.mockResolvedValueOnce(itemResponse(completed));

    // when
    const completing = store.buy();
    const changingWhileRunning = store.statusChanging;
    await completing;

    // then
    expect(changingWhileRunning).toBe(true);
    expect(andyShopping.POST).toHaveBeenCalledWith('/shopping-items/{id}/buy', { params: { path: { id: 'item-1' } } });
    expect(store.item?.data.status).toBe('BOUGHT');
    expect(store.statusChanging).toBe(false);
  });

  it('that reopening should result into a request to reopen', async () => {
    // given
    const { store, andyShopping } = await loadedStore();

    // when
    await store.reopen();

    // then
    expect(andyShopping.POST).toHaveBeenCalledWith('/shopping-items/{id}/reopen', {
      params: { path: { id: 'item-1' } },
    });
    expect(store.statusError).toBe(false);
  });

  it('that a rejected status change should result into a status error', async () => {
    // given
    const { store, andyShopping } = await loadedStore();
    andyShopping.POST.mockResolvedValueOnce(failedResponse(404));

    // when
    await store.buy();

    // then
    expect(store.statusError).toBe(true);
    expect(store.item).toEqual(SHOPPING_ITEM);
  });

  it('that an unreachable backend while changing the status should result into a status error', async () => {
    // given
    const { store, andyShopping } = await loadedStore();
    andyShopping.POST.mockRejectedValueOnce(new Error('network down'));

    // when
    await store.reopen();

    // then
    expect(store.statusError).toBe(true);
    expect(store.statusChanging).toBe(false);
  });

  it('that changing the status without item should result into no request', async () => {
    // given
    const { store, andyShopping } = createStore();

    // when
    await store.buy();

    // then
    expect(andyShopping.POST).not.toHaveBeenCalled();
  });
});
