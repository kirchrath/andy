import { describe, expect, it, vi } from 'vitest';

import { fakeAndyTargetClient, TARGET } from '../test';
import { TargetStore } from './TargetStore';

function createStore() {
  const andyTarget = fakeAndyTargetClient();
  const redirect = vi.fn();
  return { store: new TargetStore(andyTarget.client, redirect), andyTarget, redirect };
}

function status(code: number) {
  return { data: undefined, error: undefined, response: new Response(null, { status: code }) } as never;
}

describe('TargetStore', () => {
  it('that loading should result into the sources and finding one by its id', async () => {
    // given
    const { store, andyTarget } = createStore();

    // when
    await store.load();

    // then
    expect(andyTarget.GET).toHaveBeenCalledWith('/targets');
    expect(store.items).toEqual([TARGET]);
    expect(store.loadState).toBe('loaded');
    expect(store.find('target-1')).toEqual(TARGET);
    expect(store.find('x')).toBeUndefined();
  });

  it('that a failing or unreachable load should result into the failed state', async () => {
    // given
    const { store, andyTarget } = createStore();
    andyTarget.GET.mockResolvedValueOnce(status(500));

    // when
    await store.load();

    // then
    expect(store.loadState).toBe('failed');

    // given
    andyTarget.GET.mockRejectedValueOnce(new Error('offline'));

    // when
    await store.load();

    // then
    expect(store.loadState).toBe('failed');
  });

  it('that creating, updating and deleting should result into a request and a reloaded list', async () => {
    // given
    const { store, andyTarget } = createStore();

    // when / then
    expect(await store.create({ type: 'CALDAV', kind: 'TASK', name: 'x' })).toBe(true);
    expect(andyTarget.POST).toHaveBeenCalledWith('/targets', {
      body: { type: 'CALDAV', kind: 'TASK', name: 'x' },
    });
    expect(await store.update('target-1', { name: 'y', paused: false, version: 3 })).toBe(true);
    expect(andyTarget.PUT).toHaveBeenCalledWith('/targets/{id}', {
      params: { path: { id: 'target-1' } },
      body: { name: 'y', paused: false, version: 3 },
    });
    expect(await store.remove('target-1')).toBe(true);
    expect(andyTarget.DELETE).toHaveBeenCalledWith('/targets/{id}', { params: { path: { id: 'target-1' } } });
    expect(andyTarget.GET).toHaveBeenCalledTimes(3);
    expect(store.saving).toBe(false);
  });

  it.each([
    [409, 'conflict'],
    [400, 'invalid'],
    [500, 'failed'],
  ])('that a refusal with status %s should result into the error %s and no reload', async (code, error) => {
    // given
    const { store, andyTarget } = createStore();
    andyTarget.PUT.mockResolvedValueOnce(status(code));

    // when / then
    expect(await store.update('target-1', { name: 'y', paused: false, version: 3 })).toBe(false);
    expect(store.error).toBe(error);
    expect(andyTarget.GET).not.toHaveBeenCalled();

    // when
    store.clearError();

    // then
    expect(store.error).toBeNull();
  });

  it('that an unreachable service should result into a failed change', async () => {
    // given
    const { store, andyTarget } = createStore();
    andyTarget.DELETE.mockRejectedValueOnce(new Error('offline'));

    // when / then
    expect(await store.remove('target-1')).toBe(false);
    expect(store.error).toBe('failed');
  });

  it('that testing should result into the answer of the source while it is testing', async () => {
    // given
    const { store, andyTarget } = createStore();

    // when
    const test = store.test('target-1');

    // then
    expect(store.isTesting('target-1')).toBe(true);
    expect(store.result('target-1')).toBeUndefined();

    // when
    await test;

    // then
    expect(andyTarget.POST).toHaveBeenCalledWith('/targets/{id}/test', { params: { path: { id: 'target-1' } } });
    expect(store.result('target-1')).toEqual({ success: true, message: 'Connected' });
    expect(store.isTesting('target-1')).toBe(false);
  });

  it('that a refused or unreachable test should result into an unsuccessful answer', async () => {
    // given
    const { store, andyTarget } = createStore();
    andyTarget.POST.mockResolvedValueOnce(status(404));

    // when
    await store.test('target-1');

    // then
    expect(store.result('target-1')).toEqual({ success: false });

    // given
    andyTarget.POST.mockRejectedValueOnce(new Error('offline'));

    // when
    await store.test('target-2');

    // then
    expect(store.result('target-2')).toEqual({ success: false });
  });

  it('that connecting should result into the redirect to the provider and a failure into an error', async () => {
    // given
    const { store, andyTarget, redirect } = createStore();

    // when
    await store.connect('target-1');

    // then
    expect(andyTarget.POST).toHaveBeenCalledWith('/targets/{id}/connect', { params: { path: { id: 'target-1' } } });
    expect(redirect).toHaveBeenCalledWith('https://accounts.example.org/consent');

    // given
    andyTarget.POST.mockResolvedValueOnce(status(400));

    // when
    await store.connect('target-1');

    // then
    expect(store.error).toBe('failed');

    // given
    andyTarget.POST.mockRejectedValueOnce(new Error('offline'));
    store.clearError();

    // when
    await store.connect('target-1');

    // then
    expect(store.error).toBe('failed');
    expect(redirect).toHaveBeenCalledTimes(1);
  });
});
