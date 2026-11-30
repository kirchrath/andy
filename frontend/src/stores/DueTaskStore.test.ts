import { describe, expect, it, vi } from 'vitest';

import type { TaskListDto, TaskListItemDto } from '../api';
import { fakeAndyTaskClient, fakePushConnector } from '../test';
import { DueTaskStore } from './DueTaskStore';
import { LifeAreaStore } from './LifeAreaStore';

type Response = Awaited<ReturnType<ReturnType<typeof fakeAndyTaskClient>['GET']>>;

const FROM = new Date(2026, 10, 1);
const TO = new Date(2026, 11, 1);

function task(id: string): TaskListItemDto {
  return {
    area: 'PERSONAL',
    tags: [],
    id,
    title: `Task ${id}`,
    dueDate: '2026-11-30T09:00:00Z',
    priority: 'NORMAL',
    status: 'OPEN',
    edited: false,
  };
}

function response(items: TaskListItemDto[]): Response {
  const data: TaskListDto = { items, totalPages: 1, totalCount: items.length };
  return { data, error: undefined, response: new Response() };
}

function createStore() {
  const andyTask = fakeAndyTaskClient();
  const push = fakePushConnector();
  const lifeAreaStore = new LifeAreaStore();
  return { store: new DueTaskStore(andyTask.client, push.connect, lifeAreaStore), andyTask, push, lifeAreaStore };
}

function deferred() {
  let resolve: (value: Response) => void = () => undefined;
  let reject: (reason: Error) => void = () => undefined;
  const promise = new Promise<Response>((onResolve, onReject) => {
    resolve = onResolve;
    reject = onReject;
  });
  return { promise, resolve, reject };
}

describe('DueTaskStore', () => {
  it('that loading a range should result into the tasks due in it', async () => {
    // given
    const { store, andyTask } = createStore();
    andyTask.GET.mockResolvedValueOnce(response([task('a')]));

    // when
    await store.load(FROM, TO, null);

    // then
    expect(andyTask.GET).toHaveBeenCalledWith('/tasks/due', {
      params: { query: { from: FROM.toISOString(), to: TO.toISOString() } },
    });
    expect(store.items.map(({ id }) => id)).toEqual(['a']);
    expect(store.loadError).toBe(false);
  });

  it('that a project and a life area should result into a request limited to them', async () => {
    // given
    const { store, andyTask, lifeAreaStore } = createStore();
    lifeAreaStore.changeFilter('WORK');

    // when
    await store.load(FROM, TO, 'project-1');

    // then
    expect(andyTask.GET).toHaveBeenCalledWith('/tasks/due', {
      params: { query: { from: FROM.toISOString(), to: TO.toISOString(), area: ['WORK'], project: 'project-1' } },
    });
  });

  it('that a failed response should result into a load error without tasks', async () => {
    // given
    const { store, andyTask } = createStore();
    andyTask.GET.mockResolvedValueOnce({
      data: undefined,
      error: undefined,
      response: new Response(null, { status: 500 }),
    });

    // when
    await store.load(FROM, TO, null);

    // then
    expect(store.loadError).toBe(true);
    expect(store.items).toEqual([]);
  });

  it('that an unreachable backend should result into a load error', async () => {
    // given
    const { store, andyTask } = createStore();
    andyTask.GET.mockRejectedValueOnce(new Error('network down'));

    // when
    await store.load(FROM, TO, null);

    // then
    expect(store.loadError).toBe(true);
  });

  it('that an outdated response or failure should result into the tasks of the latest range', async () => {
    // given
    const { store, andyTask } = createStore();
    const first = deferred();
    const second = deferred();
    andyTask.GET.mockReturnValueOnce(first.promise).mockReturnValueOnce(second.promise);
    const firstLoad = store.load(FROM, TO, null);
    const secondLoad = store.load(TO, TO, null);

    // when
    second.resolve(response([task('december')]));
    await secondLoad;
    first.reject(new Error('network down'));
    await firstLoad;
    const afterFailure = store.loadError;
    const third = deferred();
    andyTask.GET.mockReturnValueOnce(third.promise).mockResolvedValueOnce(response([task('last')]));
    const thirdLoad = store.load(FROM, TO, null);
    await store.load(FROM, TO, null);
    third.resolve(response([task('outdated')]));
    await thirdLoad;

    // then
    expect(afterFailure).toBe(false);
    expect(store.items.map(({ id }) => id)).toEqual(['last']);
  });

  it('that a signal and a reconnect should result into a reload of the last range', async () => {
    // given
    const { store, andyTask, push } = createStore();
    await store.load(FROM, TO, null);
    store.connect();
    store.connect();

    // when
    push.handlers[0]?.onSignal({ id: 'task-1' });
    push.handlers[0]?.onConnected();
    push.handlers[0]?.onDisconnected();

    // then
    expect(push.connect).toHaveBeenCalledTimes(1);
    await vi.waitFor(() => {
      expect(andyTask.GET).toHaveBeenCalledTimes(3);
    });
  });

  it('that connecting without a range should result into no request', () => {
    // given
    const { store, andyTask, push } = createStore();
    store.connect();

    // when
    push.handlers[0]?.onSignal({ id: 'task-1' });

    // then
    expect(andyTask.GET).not.toHaveBeenCalled();
  });

  it('that disconnecting should result into a closed connection', async () => {
    // given
    const { store, push } = createStore();
    store.connect();

    // when
    await store.disconnect();
    await store.disconnect();

    // then
    expect(push.close).toHaveBeenCalledTimes(1);
  });

  it('that another life area while connected should result into a reload, otherwise into no request', async () => {
    // given
    const { store, andyTask, lifeAreaStore } = createStore();
    await store.load(FROM, TO, null);

    // when
    lifeAreaStore.changeFilter('WORK');

    // then
    expect(andyTask.GET).toHaveBeenCalledTimes(1);

    // when
    store.connect();
    lifeAreaStore.changeFilter('PERSONAL');

    // then
    await vi.waitFor(() => {
      expect(andyTask.GET).toHaveBeenCalledTimes(2);
    });
  });
});
