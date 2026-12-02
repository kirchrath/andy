import { describe, expect, it } from 'vitest';

import { fakeAndyGraphClient, GRAPH } from '../test';
import { GRAPH_DEFAULT_LIMIT, GRAPH_MAX_LIMIT, GRAPH_MIN_LIMIT, GraphStore, NODE_KINDS } from './GraphStore';
import { LifeAreaStore } from './LifeAreaStore';

type GraphResponse = Awaited<ReturnType<ReturnType<typeof fakeAndyGraphClient>['GET']>>;

function createStore(andyGraph = fakeAndyGraphClient(), lifeAreaStore = new LifeAreaStore()) {
  return { store: new GraphStore(andyGraph.client, lifeAreaStore), andyGraph, lifeAreaStore };
}

function lastQuery(andyGraph: ReturnType<typeof fakeAndyGraphClient>): Record<string, unknown> {
  const call = andyGraph.GET.mock.calls.at(-1) as unknown as [string, { params: { query: Record<string, unknown> } }];
  return call[1].params.query;
}

function deferred() {
  let resolve: (value: GraphResponse) => void = () => undefined;
  const promise = new Promise<GraphResponse>((onResolve) => {
    resolve = onResolve;
  });
  return { promise, resolve };
}

describe('GraphStore', () => {
  it('that entering should result into the graph loaded with the default limit and without filters', async () => {
    // given
    const { store, andyGraph } = createStore();

    // when
    await store.enter();

    // then
    expect(store.graph).toEqual(GRAPH);
    expect(store.loading).toBe(false);
    expect(store.loadError).toBe(false);
    expect(andyGraph.GET).toHaveBeenCalledWith('/graph', {
      params: { query: { limit: GRAPH_DEFAULT_LIMIT, all: false } },
    });
    expect(store.kinds).toEqual(NODE_KINDS);
  });

  it('that the shown life areas should apply and a change of them should result into a reload while entered', async () => {
    // given
    const { store, andyGraph, lifeAreaStore } = createStore();
    await store.enter();
    andyGraph.GET.mockClear();

    // when
    lifeAreaStore.changeFilter('WORK');

    // then
    await Promise.resolve();
    expect(lastQuery(andyGraph)).toMatchObject({ area: ['WORK'] });

    // when
    store.leave();
    andyGraph.GET.mockClear();
    lifeAreaStore.changeFilter('PERSONAL');

    // then
    expect(andyGraph.GET).not.toHaveBeenCalled();
  });

  it('that the limit should be kept within the allowed range and an unchanged one should not reload', async () => {
    // given
    const { store, andyGraph } = createStore();
    await store.enter();
    andyGraph.GET.mockClear();

    // when
    await store.changeLimit(50);
    await store.changeLimit(50);
    const low = store.limit;
    await store.changeLimit(1_000_000);
    const high = store.limit;
    await store.changeLimit(Number.NaN);
    await store.changeLimit(250.4);

    // then
    expect(low).toBe(GRAPH_MIN_LIMIT);
    expect(high).toBe(GRAPH_MAX_LIMIT);
    expect(store.limit).toBe(250);
    expect(andyGraph.GET).toHaveBeenCalledTimes(4);
  });

  it('that toggling kinds should result into a kind filter, in the order of the kinds, and all kinds into none', async () => {
    // given
    const { store, andyGraph } = createStore();
    await store.enter();

    // when
    await store.toggleKind('DAY');
    await store.toggleKind('TAG');

    // then
    expect(store.kinds).toEqual([
      'TASK',
      'NOTE',
      'APPOINTMENT',
      'ALERT',
      'INVOICE',
      'CONTRACT',
      'SHOPPING_ITEM',
      'PROJECT',
    ]);
    expect(lastQuery(andyGraph)).toMatchObject({
      kind: ['TASK', 'NOTE', 'APPOINTMENT', 'ALERT', 'INVOICE', 'CONTRACT', 'SHOPPING_ITEM', 'PROJECT'],
    });

    // when
    await store.toggleKind('DAY');
    await store.toggleKind('TAG');

    // then
    expect(store.kinds).toEqual(NODE_KINDS);
    expect(lastQuery(andyGraph)).not.toHaveProperty('kind');
  });

  it('that no kind at all should result into no kind filter', async () => {
    // given
    const { store, andyGraph } = createStore();
    await store.enter();

    // when
    for (const kind of NODE_KINDS) {
      await store.toggleKind(kind);
    }

    // then
    expect(store.kinds).toEqual([]);
    expect(lastQuery(andyGraph)).not.toHaveProperty('kind');
  });

  it('that project, tag, period and all should result into the query and unchanged values into no reload', async () => {
    // given
    const { store, andyGraph } = createStore();
    await store.enter();
    andyGraph.GET.mockClear();

    // when
    await store.changeProject('project-1');
    await store.changeProject('project-1');
    await store.changeTag('home');
    await store.changeTag('home');
    await store.changePeriod('2026-12-01', '2026-12-31');
    await store.changePeriod('2026-12-01', '2026-12-31');
    await store.changeAll(true);
    await store.changeAll(true);

    // then
    expect(andyGraph.GET).toHaveBeenCalledTimes(4);
    expect(lastQuery(andyGraph)).toEqual({
      limit: GRAPH_DEFAULT_LIMIT,
      all: true,
      project: 'project-1',
      tag: 'home',
      from: '2026-12-01',
      to: '2026-12-31',
    });

    // when
    await store.changeProject(null);
    await store.changeTag(null);
    await store.changePeriod('', '');

    // then
    expect(lastQuery(andyGraph)).toEqual({ limit: GRAPH_DEFAULT_LIMIT, all: true });
  });

  it('that filtering by a node should result into its tag, its day or its project', async () => {
    // given
    const { store } = createStore();
    await store.enter();
    const [, , , , , , , project, tag, day] = GRAPH.nodes;

    // when / then
    await store.filterBy(tag as never);
    expect(store.tag).toBe('home');
    await store.filterBy(day as never);
    expect([store.from, store.to]).toEqual(['2026-12-01', '2026-12-01']);
    await store.filterBy(project as never);
    expect(store.project).toBe('project-1');
    await store.filterBy(GRAPH.nodes[0] as never);
    await store.filterBy({ ...(day as object), date: undefined } as never);
    expect(store.tag).toBe('home');
  });

  it('that selecting should result into the selected node as long as the graph has it', async () => {
    // given
    const { store } = createStore();
    await store.enter();

    // when
    store.select('note-1');

    // then
    expect(store.selected?.label).toBe('Owners meeting');

    // when
    store.select('gone');

    // then
    expect(store.selected).toBeNull();
    store.select(null);
    expect(store.selectedId).toBeNull();
  });

  it('that no graph yet should result into no selected node', () => {
    // given
    const { store } = createStore();
    store.select('note-1');

    // then
    expect(store.selected).toBeNull();
  });

  it('that a failing or unreachable backend should result into a load error and a later success into none', async () => {
    // given
    const { store, andyGraph } = createStore();
    andyGraph.GET.mockResolvedValueOnce({
      data: undefined,
      error: undefined,
      response: new Response(null, { status: 500 }),
    });

    // when
    await store.load();

    // then
    expect(store.loadError).toBe(true);
    expect(store.graph).toBeNull();

    // when
    andyGraph.GET.mockRejectedValueOnce(new Error('offline'));
    await store.load();

    // then
    expect(store.loadError).toBe(true);

    // when
    await store.load();

    // then
    expect(store.loadError).toBe(false);
    expect(store.graph).toEqual(GRAPH);
  });

  it('that only the response of the latest request should be shown', async () => {
    // given
    const { store, andyGraph } = createStore();
    const slow = deferred();
    andyGraph.GET.mockReturnValueOnce(slow.promise);
    const first = store.load();
    const second = store.load();
    await second;

    // when
    slow.resolve({ data: { ...GRAPH, nodes: [] }, error: undefined, response: new Response() });
    await first;

    // then
    expect(store.graph).toEqual(GRAPH);
    expect(store.loading).toBe(false);
  });

  it('that a stale failure should not show an error', async () => {
    // given
    const { store, andyGraph } = createStore();
    let fail: (error: Error) => void = () => undefined;
    andyGraph.GET.mockReturnValueOnce(
      new Promise<GraphResponse>((_resolve, reject) => {
        fail = reject;
      }),
    );
    const first = store.load();
    await store.load();

    // when
    fail(new Error('late'));
    await first;

    // then
    expect(store.loadError).toBe(false);
  });
});
