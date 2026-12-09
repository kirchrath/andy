import { describe, expect, it, vi } from 'vitest';

import { fakeAndySourceClient, SOURCE } from '../test';
import { SourceStore } from './SourceStore';

function createStore() {
  const andySource = fakeAndySourceClient();
  const redirect = vi.fn();
  return { store: new SourceStore(andySource.client, redirect), andySource, redirect };
}

function status(code: number) {
  return { data: undefined, error: undefined, response: new Response(null, { status: code }) } as never;
}

describe('SourceStore', () => {
  it('that loading should result into the sources and finding one by its id', async () => {
    // given
    const { store, andySource } = createStore();

    // when
    await store.load();

    // then
    expect(andySource.GET).toHaveBeenCalledWith('/sources');
    expect(store.items).toEqual([SOURCE]);
    expect(store.loadState).toBe('loaded');
    expect(store.find('source-1')).toEqual(SOURCE);
    expect(store.find('x')).toBeUndefined();
  });

  it('that a failing or unreachable load should result into the failed state', async () => {
    // given
    const { store, andySource } = createStore();
    andySource.GET.mockResolvedValueOnce(status(500));

    // when
    await store.load();

    // then
    expect(store.loadState).toBe('failed');

    // given
    andySource.GET.mockRejectedValueOnce(new Error('offline'));

    // when
    await store.load();

    // then
    expect(store.loadState).toBe('failed');
  });

  it('that creating, updating and deleting should result into a request and a reloaded list', async () => {
    // given
    const { store, andySource } = createStore();

    // when / then
    expect(await store.create({ type: 'MAIL_IMAP', name: 'x', username: 'u', since: '2026-01-01' })).toBe(true);
    expect(andySource.POST).toHaveBeenCalledWith('/sources', {
      body: { type: 'MAIL_IMAP', name: 'x', username: 'u', since: '2026-01-01' },
    });
    expect(await store.update('source-1', { name: 'y', username: 'u', version: 3 })).toBe(true);
    expect(andySource.PUT).toHaveBeenCalledWith('/sources/{id}', {
      params: { path: { id: 'source-1' } },
      body: { name: 'y', username: 'u', version: 3 },
    });
    expect(await store.remove('source-1')).toBe(true);
    expect(andySource.DELETE).toHaveBeenCalledWith('/sources/{id}', { params: { path: { id: 'source-1' } } });
    expect(andySource.GET).toHaveBeenCalledTimes(3);
    expect(store.saving).toBe(false);
  });

  it.each([
    [409, 'conflict'],
    [400, 'invalid'],
    [500, 'failed'],
  ])('that a refusal with status %s should result into the error %s and no reload', async (code, error) => {
    // given
    const { store, andySource } = createStore();
    andySource.PUT.mockResolvedValueOnce(status(code));

    // when / then
    expect(await store.update('source-1', { name: 'y', username: 'u', version: 3 })).toBe(false);
    expect(store.error).toBe(error);
    expect(andySource.GET).not.toHaveBeenCalled();

    // when
    store.clearError();

    // then
    expect(store.error).toBeNull();
  });

  it('that an unreachable service should result into a failed change', async () => {
    // given
    const { store, andySource } = createStore();
    andySource.DELETE.mockRejectedValueOnce(new Error('offline'));

    // when / then
    expect(await store.remove('source-1')).toBe(false);
    expect(store.error).toBe('failed');
  });

  it('that testing should result into the answer of the source while it is testing', async () => {
    // given
    const { store, andySource } = createStore();

    // when
    const test = store.test('source-1');

    // then
    expect(store.isTesting('source-1')).toBe(true);
    expect(store.result('source-1')).toBeUndefined();

    // when
    await test;

    // then
    expect(andySource.POST).toHaveBeenCalledWith('/sources/{id}/test', { params: { path: { id: 'source-1' } } });
    expect(store.result('source-1')).toEqual({ success: true, message: 'Connected' });
    expect(store.isTesting('source-1')).toBe(false);
  });

  it('that a refused or unreachable test should result into an unsuccessful answer', async () => {
    // given
    const { store, andySource } = createStore();
    andySource.POST.mockResolvedValueOnce(status(404));

    // when
    await store.test('source-1');

    // then
    expect(store.result('source-1')).toEqual({ success: false });

    // given
    andySource.POST.mockRejectedValueOnce(new Error('offline'));

    // when
    await store.test('source-2');

    // then
    expect(store.result('source-2')).toEqual({ success: false });
  });

  it('that connecting should result into the redirect to the provider and a failure into an error', async () => {
    // given
    const { store, andySource, redirect } = createStore();

    // when
    await store.connect('source-1');

    // then
    expect(andySource.POST).toHaveBeenCalledWith('/sources/{id}/connect', { params: { path: { id: 'source-1' } } });
    expect(redirect).toHaveBeenCalledWith('https://accounts.example.org/consent');

    // given
    andySource.POST.mockResolvedValueOnce(status(400));

    // when
    await store.connect('source-1');

    // then
    expect(store.error).toBe('failed');

    // given
    andySource.POST.mockRejectedValueOnce(new Error('offline'));
    store.clearError();

    // when
    await store.connect('source-1');

    // then
    expect(store.error).toBe('failed');
    expect(redirect).toHaveBeenCalledTimes(1);
  });
});
