import { describe, expect, it } from 'vitest';

import { CONTRACT, fakeAndyContractClient } from '../test';
import { ContractStore } from './ContractStore';

function createStore(contract: typeof CONTRACT | null = CONTRACT) {
  const andyContract = fakeAndyContractClient(undefined, contract);
  return { store: new ContractStore(andyContract.client), andyContract };
}

function status(code: number) {
  return { data: undefined, error: undefined, response: new Response(null, { status: code }) } as never;
}

describe('ContractStore', () => {
  it('that loading should result into the contract', async () => {
    // given
    const { store, andyContract } = createStore();

    // when
    await store.load('contract-1');

    // then
    expect(andyContract.GET).toHaveBeenCalledWith('/contracts/{id}', { params: { path: { id: 'contract-1' } } });
    expect(store.contract).toEqual(CONTRACT);
    expect(store.loadState).toBe('loaded');
  });

  it('that a missing, failing or unreachable contract should result into the matching load state', async () => {
    // given
    const missing = createStore(null);

    // when
    await missing.store.load('x');

    // then
    expect(missing.store.loadState).toBe('notFound');
    expect(missing.store.contract).toBeNull();

    // given
    const { store, andyContract } = createStore();
    andyContract.GET.mockResolvedValueOnce(status(500));

    // when
    await store.load('contract-1');

    // then
    expect(store.loadState).toBe('failed');

    // given
    andyContract.GET.mockRejectedValueOnce(new Error('offline'));

    // when
    await store.reload();

    // then
    expect(store.loadState).toBe('failed');
  });

  it('that reloading without a contract should do nothing', async () => {
    // given
    const { store, andyContract } = createStore();

    // when
    await store.reload();

    // then
    expect(andyContract.GET).not.toHaveBeenCalled();
  });

  it('that a late answer for a previous contract should result into the latest contract only', async () => {
    // given
    const { store, andyContract } = createStore();
    let resolveFirst: (value: unknown) => void = () => undefined;
    andyContract.GET.mockReturnValueOnce(new Promise((resolve) => (resolveFirst = resolve)) as never);
    let rejectSecond: (reason: Error) => void = () => undefined;
    andyContract.GET.mockReturnValueOnce(new Promise((_, reject) => (rejectSecond = reject)) as never);

    // when
    const first = store.load('first');
    const second = store.load('second');
    await store.load('third');
    resolveFirst({ data: undefined, error: undefined, response: new Response(null, { status: 500 }) });
    rejectSecond(new Error('late'));
    await Promise.all([first, second]);

    // then
    expect(store.loadState).toBe('loaded');
    expect(store.id).toBe('third');
  });

  it('that saving should result into a request with the loaded version and the new state', async () => {
    // given
    const { store, andyContract } = createStore();
    await store.load('contract-1');
    const changed = { ...CONTRACT, audit: { ...CONTRACT.audit, version: 4 } };
    andyContract.PUT.mockResolvedValueOnce({ data: changed, error: undefined, response: new Response() });

    // when
    const saved = await store.save({ title: 'Electricity 2' });

    // then
    expect(saved).toBe(true);
    expect(andyContract.PUT).toHaveBeenCalledWith('/contracts/{id}', {
      params: { path: { id: 'contract-1' } },
      body: { content: { title: 'Electricity 2' }, version: 3 },
    });
    expect(store.contract).toEqual(changed);
    expect(store.saving).toBe(false);
  });

  it('that a refused or unreachable change should result into the matching error', async () => {
    // given
    const { store, andyContract } = createStore();
    await store.load('contract-1');

    for (const [code, error] of [
      [409, 'conflict'],
      [400, 'invalid'],
      [500, 'failed'],
    ] as const) {
      // given
      andyContract.PUT.mockResolvedValueOnce(status(code));

      // when / then
      expect(await store.save({ title: 'x' })).toBe(false);
      expect(store.saveError).toBe(error);
    }

    // given
    andyContract.POST.mockRejectedValueOnce(new Error('offline'));

    // when / then
    expect(await store.reactivate()).toBe(false);
    expect(store.saveError).toBe('failed');
  });

  it('that terminating and reactivating should result into the matching requests', async () => {
    // given
    const { store, andyContract } = createStore();
    await store.load('contract-1');

    // when
    await store.terminate('2026-12-31');
    await store.reactivate();

    // then
    expect(andyContract.POST).toHaveBeenNthCalledWith(1, '/contracts/{id}/terminate', {
      params: { path: { id: 'contract-1' } },
      body: { endDate: '2026-12-31' },
    });
    expect(andyContract.POST).toHaveBeenNthCalledWith(2, '/contracts/{id}/reactivate', {
      params: { path: { id: 'contract-1' } },
    });
  });

  it('that changes without a loaded contract should result into nothing', async () => {
    // given
    const { store, andyContract } = createStore();

    // when / then
    expect(await store.save({ title: 'x' })).toBe(false);
    expect(await store.terminate('2026-12-31')).toBe(false);
    expect(await store.reactivate()).toBe(false);
    expect(await store.remove()).toBe(false);
    expect(andyContract.PUT).not.toHaveBeenCalled();
  });

  it('that deleting should result into a request and a failing one into an error', async () => {
    // given
    const { store, andyContract } = createStore();
    await store.load('contract-1');

    // when / then
    expect(await store.remove()).toBe(true);
    expect(andyContract.DELETE).toHaveBeenCalledWith('/contracts/{id}', { params: { path: { id: 'contract-1' } } });

    // given
    andyContract.DELETE.mockResolvedValueOnce(status(500));

    // when / then
    expect(await store.remove()).toBe(false);
    expect(store.saveError).toBe('failed');

    // given
    andyContract.DELETE.mockRejectedValueOnce(new Error('offline'));

    // when / then
    expect(await store.remove()).toBe(false);
    expect(store.saveError).toBe('failed');
  });

  it('that creating should result into the id of the new contract and a refusal into an error', async () => {
    // given
    const { store, andyContract } = createStore();

    // when
    const id = await store.create({ title: 'Electricity' });

    // then
    expect(id).toBe('contract-1');
    expect(andyContract.POST).toHaveBeenCalledWith('/contracts', { body: { title: 'Electricity' } });

    // given
    andyContract.POST.mockResolvedValueOnce(status(400));

    // when / then
    expect(await store.create({ title: '' })).toBeNull();
    expect(store.saveError).toBe('invalid');

    // given
    andyContract.POST.mockRejectedValueOnce(new Error('offline'));

    // when / then
    expect(await store.create({ title: 'x' })).toBeNull();
    expect(store.saveError).toBe('failed');
  });

  it('that clearing the error should result into no error', async () => {
    // given
    const { store, andyContract } = createStore();
    andyContract.POST.mockResolvedValueOnce(status(500));
    await store.create({ title: 'x' });

    // when
    store.clearError();

    // then
    expect(store.saveError).toBeNull();
  });
});
