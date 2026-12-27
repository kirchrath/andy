import { describe, expect, it, vi } from 'vitest';

import type { AndyTenantClient, InputListItemDto } from '../api';
import { fakeAndyInputClient, fakePushConnector } from '../test';
import { InputStore } from './InputStore';

function item(id: string, status: InputListItemDto['status'] = 'RECEIVED'): InputListItemDto {
  return {
    id,
    text: `Input ${id}`,
    status,
    createdDate: '2026-11-25T10:00:00+01:00',
    createdBy: 'anna',
    waitingForAi: false,
    aiAddressUnknown: false,
    elements: [],
  };
}

function items(count: number, prefix = 'item'): InputListItemDto[] {
  return Array.from({ length: count }, (_, index) => item(`${prefix}-${String(index)}`));
}

function createStore(andyInput = fakeAndyInputClient(), push = fakePushConnector()) {
  return {
    store: new InputStore(andyInput.client, push.connect),
    andyInput,
    push,
  };
}

function respondWith(andyInput: ReturnType<typeof fakeAndyInputClient>, list: InputListItemDto[], total: number) {
  andyInput.GET.mockResolvedValueOnce(listResponse(list, total));
}

type ListResponse = Awaited<ReturnType<ReturnType<typeof fakeAndyInputClient>['GET']>>;

function listResponse(list: InputListItemDto[], total: number): ListResponse {
  return {
    data: { items: list, totalPages: Math.ceil(total / 10), totalCount: total },
    error: undefined,
    response: new Response(),
  };
}

function deferred() {
  let resolve: (value: ListResponse) => void = () => undefined;
  let reject: (reason: Error) => void = () => undefined;
  const promise = new Promise<ListResponse>((onResolve, onReject) => {
    resolve = onResolve;
    reject = onReject;
  });
  return { promise, resolve, reject };
}

describe('InputStore', () => {
  it('that loading initially should result into the first page of ten entries', async () => {
    // given
    const { store, andyInput } = createStore();
    respondWith(andyInput, items(10), 25);

    // when
    await store.loadInitial();

    // then
    expect(andyInput.GET).toHaveBeenCalledWith('/inputs', { params: { query: { page: 0, size: 10 } } });
    expect(store.items).toHaveLength(10);
    expect(store.totalCount).toBe(25);
    expect(store.hasMore).toBe(true);
    expect(store.loading).toBe(false);
  });

  it('that loading more should result into the next page without entries already shown', async () => {
    // given
    const { store, andyInput } = createStore();
    respondWith(andyInput, items(10), 21);
    await store.loadInitial();
    respondWith(andyInput, [item('item-9'), ...items(10, 'older')], 21);

    // when
    await store.loadMore();

    // then
    expect(andyInput.GET).toHaveBeenLastCalledWith('/inputs', {
      params: { query: { page: 1, size: 10 } },
    });
    expect(store.items).toHaveLength(20);
    expect(store.items.filter((entry) => entry.id === 'item-9')).toHaveLength(1);
  });

  it('that refreshing should result into reloading all visible entries', async () => {
    // given
    const { store, andyInput } = createStore();
    respondWith(andyInput, items(10), 30);
    await store.loadInitial();
    respondWith(andyInput, items(10, 'older'), 30);
    await store.loadMore();

    // when
    await store.refresh();

    // then
    expect(andyInput.GET).toHaveBeenLastCalledWith('/inputs', {
      params: { query: { page: 0, size: 20 } },
    });
  });

  it('that refreshing an empty list should result into the page size', async () => {
    // given
    const { store, andyInput } = createStore();

    // when
    await store.refresh();

    // then
    expect(andyInput.GET).toHaveBeenLastCalledWith('/inputs', {
      params: { query: { page: 0, size: 10 } },
    });
  });

  it('that refreshing more than one hundred entries should result into the largest page of andy', async () => {
    // given
    const { store, andyInput } = createStore();
    respondWith(andyInput, items(120), 130);
    await store.loadInitial();

    // when
    await store.refresh();

    // then
    expect(andyInput.GET).toHaveBeenLastCalledWith('/inputs', {
      params: { query: { page: 0, size: 100 } },
    });
  });

  it('that a failed response should result into a load error', async () => {
    // given
    const { store, andyInput } = createStore();
    andyInput.GET.mockResolvedValueOnce({
      data: undefined,
      error: undefined,
      response: new Response(null, { status: 500 }),
    });

    // when
    await store.loadInitial();

    // then
    expect(store.loadError).toBe(true);
    expect(store.loading).toBe(false);
  });

  it('that an unreachable backend should result into a load error', async () => {
    // given
    const { store, andyInput } = createStore();
    andyInput.GET.mockRejectedValueOnce(new TypeError('Failed to fetch'));

    // when
    await store.loadInitial();

    // then
    expect(store.loadError).toBe(true);
  });

  it('that loading after an error should result into a cleared load error', async () => {
    // given
    const { store, andyInput } = createStore();
    andyInput.GET.mockRejectedValueOnce(new TypeError('Failed to fetch'));
    await store.loadInitial();

    // when
    await store.refresh();

    // then
    expect(store.loadError).toBe(false);
  });

  it('that submitting an input should result into a request and a reloaded list', async () => {
    // given
    const { store, andyInput } = createStore();

    // when
    const accepted = await store.submit('Pay the invoice');

    // then
    expect(accepted).toBe(true);
    expect(andyInput.POST).toHaveBeenCalledWith('/inputs', {
      body: { text: 'Pay the invoice' },
    });
    expect(andyInput.GET).toHaveBeenCalledTimes(1);
    expect(store.submitting).toBe(false);
    expect(store.submitError).toBeNull();
  });

  it('that retrying a failed analysis should queue the input again and reload the list', async () => {
    // given
    const { store, andyInput } = createStore();

    // when
    const accepted = await store.retryAnalysis('failed-1');

    // then
    expect(accepted).toBe(true);
    expect(andyInput.POST).toHaveBeenCalledWith('/inputs/{id}/retry', { params: { path: { id: 'failed-1' } } });
    expect(andyInput.GET).toHaveBeenCalledTimes(1);
    expect(store.retryError).toBe(false);
  });

  it('that a refused or unreachable retry should result into an error and no reload', async () => {
    // given
    const { store, andyInput } = createStore();
    andyInput.POST.mockResolvedValueOnce({
      data: undefined,
      error: undefined,
      response: new Response(null, { status: 409 }),
    });

    // when / then
    expect(await store.retryAnalysis('failed-1')).toBe(false);
    expect(store.retryError).toBe(true);

    // given
    andyInput.POST.mockRejectedValueOnce(new Error('offline'));

    // when / then
    expect(await store.retryAnalysis('failed-1')).toBe(false);
    expect(store.retryError).toBe(true);
    expect(andyInput.GET).not.toHaveBeenCalled();
  });

  it('that a rejected input should result into an invalid input error', async () => {
    // given
    const { store, andyInput } = createStore();
    andyInput.POST.mockResolvedValueOnce({
      data: { id: '' },
      error: undefined,
      response: new Response(null, { status: 400 }),
    });

    // when
    const accepted = await store.submit('x');

    // then
    expect(accepted).toBe(false);
    expect(store.submitError).toBe('invalid');
    expect(andyInput.GET).not.toHaveBeenCalled();
  });

  it('that a server error should result into a failed submission', async () => {
    // given
    const { store, andyInput } = createStore();
    andyInput.POST.mockResolvedValueOnce({
      data: { id: '' },
      error: undefined,
      response: new Response(null, { status: 503 }),
    });

    // when
    const accepted = await store.submit('Something');

    // then
    expect(accepted).toBe(false);
    expect(store.submitError).toBe('failed');
  });

  it('that an unreachable backend should result into a failed submission', async () => {
    // given
    const { store, andyInput } = createStore();
    andyInput.POST.mockRejectedValueOnce(new TypeError('Failed to fetch'));

    // when
    const accepted = await store.submit('Something');

    // then
    expect(accepted).toBe(false);
    expect(store.submitError).toBe('failed');
    expect(store.submitting).toBe(false);
  });

  it('that a push signal should result into a refreshed list', () => {
    // given
    const { store, andyInput, push } = createStore();
    store.connect();

    // when
    push.handlers[0]?.onSignal({ id: 'event-1' });

    // then
    expect(andyInput.GET).toHaveBeenCalledTimes(1);
  });

  it('that connecting should result into one connection and a connected state without reload', () => {
    // given
    const { store, andyInput, push } = createStore();

    // when
    store.connect();
    store.connect();
    push.handlers[0]?.onConnected();

    // then
    expect(push.connect).toHaveBeenCalledTimes(1);
    expect(store.connection).toBe('connected');
    expect(andyInput.GET).not.toHaveBeenCalled();
  });

  it('that an interrupted connection should result into a disconnected state and a reload after reconnecting', () => {
    // given
    const { store, andyInput, push } = createStore();
    store.connect();
    push.handlers[0]?.onConnected();

    // when
    push.handlers[0]?.onDisconnected();
    const stateWhileInterrupted = store.connection;
    push.handlers[0]?.onConnected();

    // then
    expect(stateWhileInterrupted).toBe('disconnected');
    expect(store.connection).toBe('connected');
    expect(andyInput.GET).toHaveBeenCalledTimes(1);
  });

  it('that disconnecting should result into a closed connection and an idle state', async () => {
    // given
    const { store, push } = createStore();
    store.connect();

    // when
    await store.disconnect();

    // then
    expect(push.close).toHaveBeenCalledTimes(1);
    expect(store.connection).toBe('idle');
  });

  it('that disconnecting without connection should result into no error', async () => {
    // given
    const { store, push } = createStore();

    // when
    await store.disconnect();

    // then
    expect(push.close).not.toHaveBeenCalled();
  });

  it('that a store from a client without overrides should result into usable defaults', () => {
    // given
    const client = { GET: vi.fn(), POST: vi.fn() } as unknown as AndyTenantClient;

    // when
    const store = new InputStore(client, fakePushConnector().connect);

    // then
    expect(store.items).toEqual([]);
    expect(store.connection).toBe('idle');
  });

  it('that an outdated response should result into the list of the latest request', async () => {
    // given
    const { store, andyInput } = createStore();
    const first = deferred();
    const second = deferred();
    andyInput.GET.mockReturnValueOnce(first.promise).mockReturnValueOnce(second.promise);
    const firstLoad = store.loadInitial();
    const secondLoad = store.loadInitial();

    // when
    second.resolve(listResponse([item('newer')], 1));
    await secondLoad;
    first.resolve(listResponse([item('older')], 1));
    await firstLoad;

    // then
    expect(store.items.map(({ id }) => id)).toEqual(['newer']);
    expect(store.loading).toBe(false);
  });

  it('that an outdated failure should result into no load error', async () => {
    // given
    const { store, andyInput } = createStore();
    const first = deferred();
    andyInput.GET.mockReturnValueOnce(first.promise).mockResolvedValueOnce(listResponse([item('newer')], 1));
    const firstLoad = store.loadInitial();
    await store.loadInitial();

    // when
    first.reject(new Error('network down'));
    await firstLoad;

    // then
    expect(store.loadError).toBe(false);
    expect(store.items).toHaveLength(1);
  });

  it('that submitting with a project should result into a request with the project', async () => {
    // given
    const andyInput = fakeAndyInputClient();
    const store = new InputStore(andyInput.client, fakePushConnector().connect);

    // when
    await store.submit('Order boxes', 'project-1');

    // then
    expect(andyInput.POST).toHaveBeenCalledWith('/inputs', {
      body: expect.objectContaining({ text: 'Order boxes', projectId: 'project-1' }) as unknown,
    });
  });
});
