import { describe, expect, it } from 'vitest';

import type { ClusterDto } from '../api';
import { CLUSTER, fakeAndyKafkaClient } from '../test';
import { ClusterListStore } from './ClusterListStore';
import { LifeAreaStore } from './LifeAreaStore';

const HOME: ClusterDto = { ...CLUSTER, name: 'home', area: 'PERSONAL' };

function createStore(items: ClusterDto[] = [CLUSTER, HOME]) {
  const andyKafka = fakeAndyKafkaClient({ items });
  const lifeAreaStore = new LifeAreaStore();
  return { store: new ClusterListStore(andyKafka.client, lifeAreaStore), andyKafka, lifeAreaStore };
}

function deferred<T>() {
  let resolve: (value: T) => void = () => undefined;
  const promise = new Promise<T>((onResolve) => {
    resolve = onResolve;
  });
  return { promise, resolve };
}

describe('ClusterListStore', () => {
  it('that loading should result into the clusters', async () => {
    // given
    const { store, andyKafka } = createStore();

    // when
    const loading = store.load();
    const loadingWhileRunning = store.loading;
    await loading;

    // then
    expect(loadingWhileRunning).toBe(true);
    expect(andyKafka.GET).toHaveBeenCalledWith('/clusters');
    expect(store.items.map(({ name }) => name)).toEqual(['partner', 'home']);
    expect(store.loading).toBe(false);
    expect(store.loadError).toBe(false);
  });

  it('that a chosen or hidden life area should result into the clusters of the shown areas only', async () => {
    // given
    const { store, lifeAreaStore } = createStore();
    await store.load();

    // when
    lifeAreaStore.changeFilter('WORK');

    // then
    expect(store.items.map(({ name }) => name)).toEqual(['partner']);

    // when
    lifeAreaStore.changeFilter('ALL');
    lifeAreaStore.changeVisibility('WORK', false);

    // then
    expect(store.items.map(({ name }) => name)).toEqual(['home']);
  });

  it('that a failed response should result into a load error and keep the clusters', async () => {
    // given
    const { store, andyKafka } = createStore();
    await store.load();
    andyKafka.GET.mockResolvedValueOnce({
      data: undefined,
      error: undefined,
      response: new Response(null, { status: 500 }),
    });

    // when
    await store.load();

    // then
    expect(store.loadError).toBe(true);
    expect(store.items).toHaveLength(2);
    expect(store.loading).toBe(false);
  });

  it('that an unreachable backend should result into a load error', async () => {
    // given
    const { store, andyKafka } = createStore();
    andyKafka.GET.mockRejectedValueOnce(new Error('network down'));

    // when
    await store.load();

    // then
    expect(store.loadError).toBe(true);
    expect(store.loading).toBe(false);
  });

  it('that an outdated response should result into the latest list', async () => {
    // given
    const { store, andyKafka } = createStore();
    const first = deferred<never>();
    andyKafka.GET.mockReturnValueOnce(first.promise);
    const firstLoad = store.load();
    await store.load();

    // when
    first.resolve({ data: { items: [] }, error: undefined, response: new Response() } as never);
    await firstLoad;

    // then
    expect(store.items).toHaveLength(2);
    expect(store.loading).toBe(false);
  });

  it('that an outdated failure should result into no load error', async () => {
    // given
    const { store, andyKafka } = createStore();
    andyKafka.GET.mockImplementationOnce(
      () =>
        new Promise((_resolve, reject) =>
          setTimeout(() => {
            reject(new Error('late'));
          }, 0),
        ),
    );
    const firstLoad = store.load();
    await store.load();

    // when
    await firstLoad;

    // then
    expect(store.loadError).toBe(false);
  });

  it('that switching a cluster should result into its new state in the list', async () => {
    // given
    const { store, andyKafka } = createStore();
    await store.load();

    // when
    await store.changeEnabled('partner', false);

    // then
    expect(andyKafka.PUT).toHaveBeenCalledWith('/clusters/{name}/enabled', {
      params: { path: { name: 'partner' } },
      body: { enabled: false },
    });
    expect(store.items.find(({ name }) => name === 'partner')?.enabled).toBe(false);
    expect(store.items.find(({ name }) => name === 'home')?.enabled).toBe(true);
    expect(store.actionError).toBe(false);
  });

  it('that a failed switch should result into an action error until the next switch', async () => {
    // given
    const { store, andyKafka } = createStore();
    await store.load();

    // when
    await store.changeEnabled('unknown', true);

    // then
    expect(store.actionError).toBe(true);

    // when
    andyKafka.PUT.mockRejectedValueOnce(new Error('network down'));
    await store.changeEnabled('partner', false);

    // then
    expect(store.actionError).toBe(true);

    // when
    await store.changeEnabled('partner', false);

    // then
    expect(store.actionError).toBe(false);
  });
});
