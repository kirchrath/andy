import { describe, expect, it, vi } from 'vitest';

import { fakePushConnector } from '../test';
import { LiveListStore } from './LiveListStore';

function createStore(fetcher = vi.fn(() => Promise.resolve<string[] | undefined>(['a', 'b']))) {
  const push = fakePushConnector();
  return { store: new LiveListStore(fetcher, push.connect), fetcher, push };
}

describe('LiveListStore', () => {
  it('that loading should result into the items', async () => {
    // given
    const { store } = createStore();

    // when
    await store.load();

    // then
    expect(store.items).toEqual(['a', 'b']);
    expect(store.loading).toBe(false);
    expect(store.loadError).toBe(false);
  });

  it('that a refusing or unreachable service should result into a load error and the items staying', async () => {
    // given
    const { store, fetcher } = createStore();
    await store.load();
    fetcher.mockResolvedValueOnce(undefined);

    // when
    await store.load();

    // then
    expect(store.loadError).toBe(true);
    expect(store.items).toEqual(['a', 'b']);

    // given
    fetcher.mockRejectedValueOnce(new Error('offline'));

    // when
    await store.load();

    // then
    expect(store.loadError).toBe(true);
    expect(store.loading).toBe(false);
  });

  it('that an outdated answer or failure should result into the latest request only', async () => {
    // given
    const { store, fetcher } = createStore();
    let resolveFirst: (value: string[]) => void = () => undefined;
    fetcher.mockReturnValueOnce(new Promise<string[]>((resolve) => (resolveFirst = resolve)));
    let rejectSecond: (reason: Error) => void = () => undefined;
    fetcher.mockReturnValueOnce(new Promise<string[]>((_, reject) => (rejectSecond = reject)));

    // when
    const first = store.load();
    const second = store.load();
    const latest = store.load();
    await latest;
    resolveFirst(['old']);
    rejectSecond(new Error('late'));
    await Promise.all([first, second]);

    // then
    expect(store.items).toEqual(['a', 'b']);
    expect(store.loadError).toBe(false);
  });

  it('that signals and the connection state should result into reloads and a connection state', async () => {
    // given
    const { store, fetcher, push } = createStore();

    // when
    store.connect();
    store.connect();
    push.handlers[0]?.onConnected();
    push.handlers[0]?.onSignal({});
    await Promise.resolve();

    // then
    expect(push.connect).toHaveBeenCalledTimes(1);
    expect(store.connection).toBe('connected');
    expect(fetcher).toHaveBeenCalledTimes(1);

    // when
    push.handlers[0]?.onDisconnected();

    // then
    expect(store.connection).toBe('disconnected');

    // when
    push.handlers[0]?.onConnected();
    await Promise.resolve();

    // then
    expect(fetcher).toHaveBeenCalledTimes(2);

    // when
    await store.disconnect();

    // then
    expect(push.close).toHaveBeenCalledOnce();
    expect(store.connection).toBe('idle');
  });
});
