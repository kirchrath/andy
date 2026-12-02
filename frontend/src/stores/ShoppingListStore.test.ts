import { describe, expect, it } from 'vitest';

import type { ShoppingItemListDto, ShoppingItemListItemDto } from '../api';
import { fakeAndyShoppingClient, fakePushConnector } from '../test';
import { LifeAreaStore } from './LifeAreaStore';
import { ShoppingListStore } from './ShoppingListStore';

function item(id: string, category: string | undefined, status: ShoppingItemListItemDto['status'] = 'OPEN') {
  return {
    id,
    area: 'PERSONAL',
    name: `Item ${id}`,
    ...(category === undefined ? {} : { category }),
    status,
    edited: false,
  } as ShoppingItemListItemDto;
}

const LIST: ShoppingItemListDto = {
  items: [item('a', 'Dairy'), item('b', 'Dairy', 'BOUGHT'), item('c', 'Fruit'), item('d', undefined)],
  totalCount: 4,
};

function createStore(list: ShoppingItemListDto = LIST, lifeAreaStore = new LifeAreaStore()) {
  const andyShopping = fakeAndyShoppingClient(list, undefined, ['Dairy', 'Fruit']);
  const push = fakePushConnector();
  const store = new ShoppingListStore(andyShopping.client, push.connect, lifeAreaStore);
  return { store, andyShopping, push, lifeAreaStore };
}

describe('ShoppingListStore', () => {
  it('that loading should result into the items by category, the counts and the categories', async () => {
    // given
    const { store, andyShopping } = createStore();

    // when
    const loading = store.loadInitial();
    const loadingWhileRunning = store.loading;
    await loading;

    // then
    expect(loadingWhileRunning).toBe(true);
    expect(andyShopping.GET).toHaveBeenCalledWith('/shopping-items', { params: { query: {} } });
    expect(store.items).toHaveLength(4);
    expect(store.groups.map((group) => [group.category, group.items.length])).toEqual([
      ['Dairy', 2],
      ['Fruit', 1],
      [null, 1],
    ]);
    expect(store.openCount).toBe(3);
    expect(store.boughtCount).toBe(1);
    expect(store.categories).toEqual(['Dairy', 'Fruit']);
    expect(store.loading).toBe(false);
    expect(store.loadError).toBe(false);
  });

  it('that a failed or an unreachable load should result into a load error that a reload clears', async () => {
    // given
    const { store, andyShopping } = createStore();
    andyShopping.GET.mockResolvedValueOnce({
      data: undefined,
      error: undefined,
      response: new Response(null, { status: 500 }),
    });
    await store.loadInitial();
    const failed = store.loadError;
    andyShopping.GET.mockRejectedValueOnce(new Error('network down'));
    await store.loadInitial();
    const unreachable = store.loadError;

    // when
    await store.refresh();

    // then
    expect(failed).toBe(true);
    expect(unreachable).toBe(true);
    expect(store.loadError).toBe(false);
  });

  it('that failing categories should result into the list without suggestions', async () => {
    // given
    const GET = (path: string) =>
      Promise.resolve(
        path === '/shopping-items'
          ? { data: LIST, error: undefined, response: new Response() }
          : { data: undefined, error: undefined, response: new Response(null, { status: 500 }) },
      );
    const store = new ShoppingListStore({ GET } as never, fakePushConnector().connect, new LifeAreaStore());

    // when
    await store.loadInitial();

    // then
    expect(store.items).toHaveLength(4);
    expect(store.categories).toEqual([]);
  });

  it('that only the answer of the latest request should be shown', async () => {
    // given
    const { store, andyShopping } = createStore();
    let release: () => void = () => undefined;
    andyShopping.GET.mockImplementationOnce(
      () =>
        new Promise((resolve) => {
          release = () => {
            resolve({
              data: { items: [item('old', 'Old')], totalCount: 1 },
              error: undefined,
              response: new Response(),
            });
          };
        }),
    );
    const slow = store.loadInitial();
    await store.loadInitial();

    // when
    release();
    await slow;

    // then
    expect(store.items).toHaveLength(4);
  });

  it('that a late failure of an outdated request should not result into a load error', async () => {
    // given
    const { store, andyShopping } = createStore();
    let fail: () => void = () => undefined;
    andyShopping.GET.mockImplementationOnce(
      () =>
        new Promise((_resolve, reject) => {
          fail = () => {
            reject(new Error('late'));
          };
        }),
    );
    const slow = store.loadInitial();
    await store.loadInitial();

    // when
    fail();
    await slow;

    // then
    expect(store.loadError).toBe(false);
    expect(store.items).toHaveLength(4);
  });

  it('that choosing a project should result into a reload for it', async () => {
    // given
    const { store, andyShopping } = createStore();

    // when
    await store.changeProject('move');
    await store.changeProject('move');

    // then
    expect(store.project).toBe('move');
    expect(andyShopping.GET).toHaveBeenCalledWith('/shopping-items', { params: { query: { project: 'move' } } });
    expect(andyShopping.GET.mock.calls.filter(([path]) => path === '/shopping-items')).toHaveLength(1);
  });

  it('that ticking an open item off should result into buying it and a reloaded list', async () => {
    // given
    const { store, andyShopping } = createStore();
    await store.loadInitial();

    // when
    const toggling = store.toggle(item('a', 'Dairy'));
    const pendingWhileRunning = store.isPending('a');
    await toggling;

    // then
    expect(pendingWhileRunning).toBe(true);
    expect(andyShopping.POST).toHaveBeenCalledWith('/shopping-items/{id}/buy', { params: { path: { id: 'a' } } });
    expect(store.isPending('a')).toBe(false);
    expect(store.actionError).toBe(false);
  });

  it('that unticking a bought item should result into reopening it', async () => {
    // given
    const { store, andyShopping } = createStore();

    // when
    await store.toggle(item('b', 'Dairy', 'BOUGHT'));

    // then
    expect(andyShopping.POST).toHaveBeenCalledWith('/shopping-items/{id}/reopen', { params: { path: { id: 'b' } } });
  });

  it.each([
    [
      'a rejected request',
      () => Promise.resolve({ data: undefined, error: undefined, response: new Response(null, { status: 404 }) }),
    ],
    ['an unreachable backend', () => Promise.reject(new Error('network down'))],
  ])('that %s while ticking should result into an action error without reload', async (_name, answer) => {
    // given
    const { store, andyShopping } = createStore();
    andyShopping.POST.mockImplementationOnce(answer);

    // when
    await store.toggle(item('a', 'Dairy'));

    // then
    expect(store.actionError).toBe(true);
    expect(store.pendingIds).toEqual([]);
    expect(andyShopping.GET).not.toHaveBeenCalled();
  });

  it('that adding an item should result into a request with the filled fields and a reloaded list', async () => {
    // given
    const { store, andyShopping } = createStore();

    // when
    const added = await store.add({ area: 'WORK', name: 'Tea', quantity: 1.5, unit: 'kg', category: 'Drinks' });
    const addedBare = await store.add({ area: 'PERSONAL', name: 'Salt' });

    // then
    expect(added).toBe(true);
    expect(addedBare).toBe(true);
    expect(andyShopping.POST).toHaveBeenCalledWith('/shopping-items', {
      body: { area: 'WORK', name: 'Tea', quantity: 1.5, unit: 'kg', category: 'Drinks' },
    });
    expect(andyShopping.POST).toHaveBeenCalledWith('/shopping-items', { body: { area: 'PERSONAL', name: 'Salt' } });
    expect(andyShopping.GET).toHaveBeenCalled();
  });

  it.each([
    [
      'a rejected request',
      () => Promise.resolve({ data: undefined, error: undefined, response: new Response(null, { status: 400 }) }),
    ],
    ['an unreachable backend', () => Promise.reject(new Error('network down'))],
  ])('that %s while adding should result into an action error', async (_name, answer) => {
    // given
    const { store, andyShopping } = createStore();
    andyShopping.POST.mockImplementationOnce(answer);

    // when
    const added = await store.add({ area: 'WORK', name: 'Tea' });

    // then
    expect(added).toBe(false);
    expect(store.actionError).toBe(true);
  });

  it('that removing the bought items should result into a request for the shown areas and a reloaded list', async () => {
    // given
    const lifeAreaStore = new LifeAreaStore();
    lifeAreaStore.changeVisibility('WORK', false);
    const { store, andyShopping } = createStore(LIST, lifeAreaStore);

    // when
    await store.removeBought();

    // then
    expect(andyShopping.POST).toHaveBeenCalledWith('/shopping-items/remove-bought', {
      params: { query: { area: ['PERSONAL'] } },
    });
    expect(andyShopping.GET).toHaveBeenCalled();
    expect(store.actionError).toBe(false);
  });

  it.each([
    [
      'a rejected request',
      () => Promise.resolve({ data: undefined, error: undefined, response: new Response(null, { status: 500 }) }),
    ],
    ['an unreachable backend', () => Promise.reject(new Error('network down'))],
  ])('that %s while removing the bought items should result into an action error', async (_name, answer) => {
    // given
    const { store, andyShopping } = createStore();
    andyShopping.POST.mockImplementationOnce(answer);

    // when
    await store.removeBought();

    // then
    expect(store.actionError).toBe(true);
    expect(andyShopping.GET).not.toHaveBeenCalled();
  });

  it('that push signals should result into reloads and an interrupted connection into a reload after reconnecting', async () => {
    // given
    const { store, andyShopping, push } = createStore();
    store.connect();
    store.connect();

    // when
    push.handlers[0]?.onConnected();
    const connectedFirst = store.connection;
    push.handlers[0]?.onSignal({ id: 'a' });
    push.handlers[0]?.onDisconnected();
    const disconnected = store.connection;
    push.handlers[0]?.onConnected();

    // then
    expect(push.connect).toHaveBeenCalledTimes(1);
    expect(connectedFirst).toBe('connected');
    expect(disconnected).toBe('disconnected');
    await Promise.resolve();
    expect(andyShopping.GET.mock.calls.filter(([path]) => path === '/shopping-items').length).toBeGreaterThanOrEqual(2);
  });

  it('that disconnecting should result into a closed connection that a later connect opens again', async () => {
    // given
    const { store, push } = createStore();
    store.connect();

    // when
    await store.disconnect();
    store.connect();

    // then
    expect(push.close).toHaveBeenCalledTimes(1);
    expect(push.connect).toHaveBeenCalledTimes(2);
    expect(store.connection).toBe('idle');
    await store.disconnect();
    await store.disconnect();
  });

  it('that changing the shown areas should result into a reload only while connected', async () => {
    // given
    const { store, andyShopping, lifeAreaStore } = createStore();
    lifeAreaStore.changeVisibility('WORK', false);
    const callsWithoutConnection = andyShopping.GET.mock.calls.length;
    store.connect();

    // when
    lifeAreaStore.changeVisibility('WORK', true);

    // then
    expect(callsWithoutConnection).toBe(0);
    await Promise.resolve();
    expect(andyShopping.GET).toHaveBeenCalled();
  });
});
