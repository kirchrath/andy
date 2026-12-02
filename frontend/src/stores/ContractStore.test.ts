import { describe, expect, it } from 'vitest';

import type { ContractDto } from '../api';
import { fakeAndyContractClient, CONTRACT } from '../test';
import { ContractStore } from './ContractStore';

type ContractResponse = Awaited<ReturnType<ReturnType<typeof fakeAndyContractClient>['PUT']>>;

const CHANGES = { counterparty: 'Vodafone', title: 'Home internet', tags: [] as string[] };

function contractResponse(contract: ContractDto): ContractResponse {
  return { data: contract, error: undefined, response: new Response() };
}

function failedResponse(status: number): ContractResponse {
  return { data: undefined, error: undefined, response: new Response(null, { status }) };
}

function withVersion(version: number): ContractDto {
  return { ...CONTRACT, audit: { ...CONTRACT.audit, version } };
}

function createStore(andyContract = fakeAndyContractClient()) {
  return { store: new ContractStore(andyContract.client), andyContract };
}

async function loadedStore(andyContract = fakeAndyContractClient()) {
  const created = createStore(andyContract);
  await created.store.load('contract-1');
  return created;
}

describe('ContractStore', () => {
  it('that loading a contract should result into the loaded contract', async () => {
    // given
    const { store, andyContract } = createStore();

    // when
    const loading = store.load('contract-1');
    const stateWhileLoading = store.loadState;
    await loading;

    // then
    expect(stateWhileLoading).toBe('loading');
    expect(andyContract.GET).toHaveBeenCalledWith('/contracts/{id}', { params: { path: { id: 'contract-1' } } });
    expect(store.id).toBe('contract-1');
    expect(store.contract).toEqual(CONTRACT);
    expect(store.loadState).toBe('loaded');
  });

  it('that loading an unknown contract should result into not found', async () => {
    // given
    const { store } = createStore(fakeAndyContractClient(undefined, null));

    // when
    await store.load('unknown');

    // then
    expect(store.contract).toBeNull();
    expect(store.loadState).toBe('notFound');
  });

  it('that a server error while loading should result into a failed load', async () => {
    // given
    const { store, andyContract } = createStore();
    andyContract.GET.mockResolvedValueOnce(failedResponse(500));

    // when
    await store.load('contract-1');

    // then
    expect(store.loadState).toBe('failed');
  });

  it('that an unreachable backend while loading should result into a failed load', async () => {
    // given
    const { store, andyContract } = createStore();
    andyContract.GET.mockRejectedValueOnce(new Error('network down'));

    // when
    await store.load('contract-1');

    // then
    expect(store.loadState).toBe('failed');
  });

  it('that loading another contract should result into no contract of the previous one meanwhile', async () => {
    // given
    const { store, andyContract } = await loadedStore();
    let resolveSecond: (response: ContractResponse) => void = () => undefined;
    andyContract.GET.mockReturnValueOnce(new Promise((resolve) => (resolveSecond = resolve)));

    // when
    const loading = store.load('contract-2');
    const contractWhileLoading = store.contract;
    resolveSecond(contractResponse(withVersion(7)));
    await loading;

    // then
    expect(contractWhileLoading).toBeNull();
    expect(store.contract?.audit.version).toBe(7);
  });

  it('that a late answer for a previous contract should result into the latest contract only', async () => {
    // given
    const { store, andyContract } = createStore();
    let resolveFirst: (response: ContractResponse) => void = () => undefined;
    let rejectOther: (error: Error) => void = () => undefined;
    andyContract.GET.mockReturnValueOnce(new Promise((resolve) => (resolveFirst = resolve)))
      .mockReturnValueOnce(new Promise((_, reject) => (rejectOther = reject)))
      .mockResolvedValueOnce(contractResponse(withVersion(9)));
    const first = store.load('contract-1');
    const other = store.load('contract-2');
    await store.load('contract-3');

    // when
    resolveFirst(contractResponse(withVersion(1)));
    rejectOther(new Error('network down'));
    await Promise.all([first, other]);

    // then
    expect(store.id).toBe('contract-3');
    expect(store.contract?.audit.version).toBe(9);
    expect(store.loadState).toBe('loaded');
  });

  it('that reloading should result into loading the current contract again', async () => {
    // given
    const { store, andyContract } = await loadedStore();

    // when
    await store.reload();

    // then
    expect(andyContract.GET).toHaveBeenCalledTimes(2);
  });

  it('that reloading without contract should result into no request', async () => {
    // given
    const { store, andyContract } = createStore();

    // when
    await store.reload();

    // then
    expect(andyContract.GET).not.toHaveBeenCalled();
  });

  it('that saving changes should result into an update with the loaded version', async () => {
    // given
    const { store, andyContract } = await loadedStore();
    andyContract.PUT.mockResolvedValueOnce(contractResponse(withVersion(4)));

    // when
    const saving = store.save(CHANGES);
    const savingWhileRunning = store.saving;
    const saved = await saving;

    // then
    expect(savingWhileRunning).toBe(true);
    expect(saved).toBe(true);
    expect(andyContract.PUT).toHaveBeenCalledWith('/contracts/{id}', {
      params: { path: { id: 'contract-1' } },
      body: { ...CHANGES, version: 3 },
    });
    expect(store.contract?.audit.version).toBe(4);
    expect(store.saving).toBe(false);
    expect(store.saveError).toBeNull();
  });

  it.each([
    [409, 'conflict'],
    [400, 'invalid'],
    [500, 'failed'],
  ] as const)('that a status %i while saving should result into the save error %s', async (status, error) => {
    // given
    const { store, andyContract } = await loadedStore();
    andyContract.PUT.mockResolvedValueOnce(failedResponse(status));

    // when
    const saved = await store.save(CHANGES);

    // then
    expect(saved).toBe(false);
    expect(store.saveError).toBe(error);
    expect(store.contract).toEqual(CONTRACT);
  });

  it('that an unreachable backend while saving should result into a failed save', async () => {
    // given
    const { store, andyContract } = await loadedStore();
    andyContract.PUT.mockRejectedValueOnce(new Error('network down'));

    // when
    const saved = await store.save(CHANGES);

    // then
    expect(saved).toBe(false);
    expect(store.saveError).toBe('failed');
  });

  it('that saving without loaded contract should result into no request', async () => {
    // given
    const { store, andyContract } = createStore(fakeAndyContractClient(undefined, null));
    await store.load('unknown');

    // when
    const saved = await store.save(CHANGES);
    const savedWithoutId = await createStore(andyContract).store.save(CHANGES);

    // then
    expect(saved).toBe(false);
    expect(savedWithoutId).toBe(false);
    expect(andyContract.PUT).not.toHaveBeenCalled();
  });

  it('that ending should result into the ended contract', async () => {
    // given
    const { store, andyContract } = await loadedStore();
    const ended: ContractDto = { ...withVersion(4), data: { ...CONTRACT.data, status: 'ENDED' } };
    andyContract.POST.mockResolvedValueOnce(contractResponse(ended));

    // when
    const ending = store.end();
    const changingWhileRunning = store.statusChanging;
    await ending;

    // then
    expect(changingWhileRunning).toBe(true);
    expect(andyContract.POST).toHaveBeenCalledWith('/contracts/{id}/end', { params: { path: { id: 'contract-1' } } });
    expect(store.contract?.data.status).toBe('ENDED');
    expect(store.statusChanging).toBe(false);
  });

  it('that reactivating should result into a request to reactivate', async () => {
    // given
    const { store, andyContract } = await loadedStore();

    // when
    await store.reactivate();

    // then
    expect(andyContract.POST).toHaveBeenCalledWith('/contracts/{id}/reactivate', {
      params: { path: { id: 'contract-1' } },
    });
    expect(store.statusError).toBe(false);
  });

  it('that a rejected status change should result into a status error', async () => {
    // given
    const { store, andyContract } = await loadedStore();
    andyContract.POST.mockResolvedValueOnce(failedResponse(404));

    // when
    await store.end();

    // then
    expect(store.statusError).toBe(true);
    expect(store.contract).toEqual(CONTRACT);
  });

  it('that an unreachable backend while changing the status should result into a status error', async () => {
    // given
    const { store, andyContract } = await loadedStore();
    andyContract.POST.mockRejectedValueOnce(new Error('network down'));

    // when
    await store.reactivate();

    // then
    expect(store.statusError).toBe(true);
    expect(store.statusChanging).toBe(false);
  });

  it('that changing the status without contract should result into no request', async () => {
    // given
    const { store, andyContract } = createStore();

    // when
    await store.end();

    // then
    expect(andyContract.POST).not.toHaveBeenCalled();
  });
});
