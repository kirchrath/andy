import { describe, expect, it } from 'vitest';

import { fakeAndyShoppingClient, fakePushConnector, SHOPPING_ITEM, SHOPPING_ITEM_CHECKED } from '../test';
import { ShoppingStore } from './ShoppingStore';

type Response_ = Awaited<ReturnType<ReturnType<typeof fakeAndyShoppingClient>['GET']>>;

const LIST = { items: [SHOPPING_ITEM, SHOPPING_ITEM_CHECKED] };

function createStore(andyShopping = fakeAndyShoppingClient(LIST), push = fakePushConnector()) {
  return { store: new ShoppingStore(andyShopping.client, push.connect), andyShopping, push };
}

function status(code: number) {
  return { data: undefined, error: undefined, response: new Response(null, { status: code }) } as never;
}

function deferred() {
  let resolve: (value: Response_) => void = () => undefined;
  let reject: (reason: Error) => void = () => undefined;
  const promise = new Promise<Response_>((onResolve, onReject) => {
    resolve = onResolve;
    reject = onReject;
  });
  return { promise, resolve, reject };
}

describe('ShoppingStore', () => {
  it('that loading should result into the open and the checked items', async () => {
    // given
    const { store, andyShopping } = createStore();

    // when
    await store.load();

    // then
    expect(andyShopping.GET).toHaveBeenCalledWith('/shopping-items');
    expect(store.open).toEqual([SHOPPING_ITEM]);
    expect(store.checked).toEqual([SHOPPING_ITEM_CHECKED]);
    expect(store.loading).toBe(false);
    expect(store.loadError).toBe(false);
  });

  it('that a failing or unreachable service while loading should result into a load error and the items staying', async () => {
    // given
    const { store, andyShopping } = createStore();
    await store.load();
    andyShopping.GET.mockResolvedValueOnce(status(500));

    // when
    await store.load();

    // then
    expect(store.loadError).toBe(true);
    expect(store.items).toHaveLength(2);

    // given
    andyShopping.GET.mockRejectedValueOnce(new Error('offline'));

    // when
    await store.load();

    // then
    expect(store.loadError).toBe(true);
    expect(store.loading).toBe(false);
  });

  it('that an outdated answer or failure should result into the latest request only', async () => {
    // given
    const { store, andyShopping } = createStore();
    const first = deferred();
    andyShopping.GET.mockReturnValueOnce(first.promise);
    const second = deferred();
    andyShopping.GET.mockReturnValueOnce(second.promise);

    // when
    const slow = store.load();
    const fast = store.load();
    second.resolve({ data: { items: [SHOPPING_ITEM] }, error: undefined, response: new Response() });
    await fast;
    first.resolve({ data: { items: [] }, error: undefined, response: new Response() });
    await slow;

    // then
    expect(store.items).toEqual([SHOPPING_ITEM]);

    // given
    const third = deferred();
    andyShopping.GET.mockReturnValueOnce(third.promise);
    const fourth = deferred();
    andyShopping.GET.mockReturnValueOnce(fourth.promise);

    // when
    const failing = store.load();
    const latest = store.load();
    fourth.resolve({ data: LIST, error: undefined, response: new Response() });
    await latest;
    third.reject(new Error('late'));
    await failing;

    // then
    expect(store.loadError).toBe(false);
    expect(store.items).toHaveLength(2);
  });

  it('that adding an item should result into a request and a reloaded list', async () => {
    // given
    const { store, andyShopping } = createStore();

    // when
    const accepted = await store.add('Eggs', 6);

    // then
    expect(accepted).toBe(true);
    expect(andyShopping.POST).toHaveBeenCalledWith('/shopping-items', { body: { text: 'Eggs', quantity: 6 } });
    expect(andyShopping.GET).toHaveBeenCalledTimes(1);
    expect(store.error).toBeNull();
  });

  it('that a refused, conflicting or unreachable change should result into the matching error', async () => {
    // given
    const { store, andyShopping } = createStore();
    andyShopping.POST.mockResolvedValueOnce(status(400));

    // when / then
    expect(await store.add('', 1)).toBe(false);
    expect(store.error).toBe('invalid');
    expect(andyShopping.GET).not.toHaveBeenCalled();

    // given
    andyShopping.PUT.mockResolvedValueOnce(status(409));

    // when / then
    expect(await store.save(SHOPPING_ITEM, 'Milk', 3)).toBe(false);
    expect(store.error).toBe('conflict');
    expect(andyShopping.GET).toHaveBeenCalledTimes(1);

    // given
    andyShopping.POST.mockResolvedValueOnce(status(500));

    // when / then
    expect(await store.add('Eggs', 1)).toBe(false);
    expect(store.error).toBe('failed');

    // given
    andyShopping.POST.mockRejectedValueOnce(new Error('offline'));

    // when / then
    expect(await store.add('Eggs', 1)).toBe(false);
    expect(store.error).toBe('failed');

    // when
    store.clearError();

    // then
    expect(store.error).toBeNull();
  });

  it('that checking and unchecking should result into the matching request', async () => {
    // given
    const { store, andyShopping } = createStore();

    // when
    await store.toggle(SHOPPING_ITEM);
    await store.toggle(SHOPPING_ITEM_CHECKED);

    // then
    expect(andyShopping.POST).toHaveBeenNthCalledWith(1, '/shopping-items/{id}/check', {
      params: { path: { id: 'milk' } },
    });
    expect(andyShopping.POST).toHaveBeenNthCalledWith(2, '/shopping-items/{id}/uncheck', {
      params: { path: { id: 'bread' } },
    });
  });

  it('that saving, deleting and removing the checked ones should result into the matching requests', async () => {
    // given
    const { store, andyShopping } = createStore();

    // when
    await store.save(SHOPPING_ITEM, 'Oat milk', 3);
    await store.remove(SHOPPING_ITEM);
    await store.removeChecked();

    // then
    expect(andyShopping.PUT).toHaveBeenCalledWith('/shopping-items/{id}', {
      params: { path: { id: 'milk' } },
      body: { text: 'Oat milk', quantity: 3, version: 1 },
    });
    expect(andyShopping.DELETE).toHaveBeenNthCalledWith(1, '/shopping-items/{id}', {
      params: { path: { id: 'milk' } },
    });
    expect(andyShopping.DELETE).toHaveBeenNthCalledWith(2, '/shopping-items/checked');
  });

  it('that an item with a running request should be pending until the request is done', async () => {
    // given
    const { store, andyShopping } = createStore();
    const answer = deferred();
    andyShopping.POST.mockReturnValueOnce(answer.promise as never);

    // when
    const toggling = store.toggle(SHOPPING_ITEM);

    // then
    expect(store.isPending('milk')).toBe(true);
    expect(store.isPending('bread')).toBe(false);

    // when
    answer.resolve({ data: undefined, error: undefined, response: new Response() });
    await toggling;

    // then
    expect(store.isPending('milk')).toBe(false);
  });

  it('that signals and the connection state should result into reloads and a connection state', async () => {
    // given
    const { store, andyShopping, push } = createStore();

    // when
    store.connect();
    store.connect();
    push.handlers[0]?.onConnected();
    push.handlers[0]?.onSignal({});
    await Promise.resolve();

    // then
    expect(push.connect).toHaveBeenCalledTimes(1);
    expect(store.connection).toBe('connected');
    expect(andyShopping.GET).toHaveBeenCalledTimes(1);

    // when
    push.handlers[0]?.onDisconnected();

    // then
    expect(store.connection).toBe('disconnected');

    // when
    push.handlers[0]?.onConnected();
    await Promise.resolve();

    // then
    expect(andyShopping.GET).toHaveBeenCalledTimes(2);

    // when
    await store.disconnect();

    // then
    expect(push.close).toHaveBeenCalledOnce();
    expect(store.connection).toBe('idle');
  });
});
