import { describe, expect, it, vi } from 'vitest';

import type { ProjectListDto, ProjectListItemDto } from '../api';
import { fakeAndyProjectClient, fakePushConnector, PROJECT } from '../test';
import { LifeAreaStore } from './LifeAreaStore';
import { ProjectListStore } from './ProjectListStore';

type ListResponse = Awaited<ReturnType<ReturnType<typeof fakeAndyProjectClient>['GET']>>;

function item(id: string, status: ProjectListItemDto['status'] = 'ACTIVE'): ProjectListItemDto {
  return {
    area: 'PERSONAL',
    id,
    name: `Project ${id}`,
    status,
    createdDate: '2026-11-26T10:00:00Z',
  };
}

function items(count: number, prefix = 'project'): ProjectListItemDto[] {
  return Array.from({ length: count }, (_, index) => item(`${prefix}-${String(index)}`));
}

function listResponse(list: ProjectListItemDto[], total: number): ListResponse {
  const data: ProjectListDto = { items: list, totalPages: Math.ceil(total / 20), totalCount: total };
  return { data, error: undefined, response: new Response() };
}

function failedResponse(status: number): ListResponse {
  return { data: undefined, error: undefined, response: new Response(null, { status }) };
}

function createStore(
  andyProject = fakeAndyProjectClient(),
  push = fakePushConnector(),
  lifeAreaStore = new LifeAreaStore(),
) {
  return {
    store: new ProjectListStore(andyProject.client, push.connect, lifeAreaStore),
    andyProject,
    push,
    lifeAreaStore,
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

describe('ProjectListStore', () => {
  it('that loading initially should result into the first page of active projects', async () => {
    // given
    const { store, andyProject } = createStore();
    andyProject.GET.mockResolvedValueOnce(listResponse(items(20), 45));

    // when
    await store.loadInitial();

    // then
    expect(andyProject.GET).toHaveBeenCalledWith('/projects', {
      params: { query: { page: 0, size: 20, status: 'ACTIVE' } },
    });
    expect(store.filter).toBe('ACTIVE');
    expect(store.items).toHaveLength(20);
    expect(store.totalCount).toBe(45);
    expect(store.hasMore).toBe(true);
    expect(store.loading).toBe(false);
  });

  it('that loading more should result into the next page without projects already shown', async () => {
    // given
    const { store, andyProject } = createStore();
    andyProject.GET.mockResolvedValueOnce(listResponse(items(20), 41));
    await store.loadInitial();
    andyProject.GET.mockResolvedValueOnce(listResponse([item('project-19'), ...items(20, 'later')], 41));

    // when
    await store.loadMore();

    // then
    expect(andyProject.GET).toHaveBeenLastCalledWith('/projects', {
      params: { query: { page: 1, size: 20, status: 'ACTIVE' } },
    });
    expect(store.items).toHaveLength(40);
  });

  it('that refreshing should result into reloading all visible projects up to the largest page', async () => {
    // given
    const { store, andyProject } = createStore();
    andyProject.GET.mockResolvedValueOnce(listResponse(items(120), 120));
    await store.loadInitial();

    // when
    await store.refresh();

    // then
    expect(andyProject.GET).toHaveBeenLastCalledWith('/projects', {
      params: { query: { page: 0, size: 100, status: 'ACTIVE' } },
    });
  });

  it('that showing all projects should result into a list without status filter', async () => {
    // given
    const { store, andyProject } = createStore();
    andyProject.GET.mockResolvedValueOnce(listResponse(items(3), 3));
    await store.loadInitial();
    andyProject.GET.mockResolvedValueOnce(listResponse([item('archived', 'ARCHIVED')], 1));

    // when
    await store.changeFilter('ALL');

    // then
    expect(andyProject.GET).toHaveBeenLastCalledWith('/projects', { params: { query: { page: 0, size: 20 } } });
    expect(store.filter).toBe('ALL');
    expect(store.items.map(({ id }) => id)).toEqual(['archived']);
  });

  it('that choosing the current filter again should result into no request', async () => {
    // given
    const { store, andyProject } = createStore();

    // when
    await store.changeFilter('ACTIVE');

    // then
    expect(andyProject.GET).not.toHaveBeenCalled();
  });

  it('that an outdated response should result into the list of the latest request', async () => {
    // given
    const { store, andyProject } = createStore();
    const first = deferred();
    const second = deferred();
    andyProject.GET.mockReturnValueOnce(first.promise).mockReturnValueOnce(second.promise);
    const firstLoad = store.loadInitial();
    const secondLoad = store.changeFilter('ARCHIVED');

    // when
    second.resolve(listResponse([item('archived', 'ARCHIVED')], 1));
    await secondLoad;
    first.resolve(listResponse([item('active')], 1));
    await firstLoad;

    // then
    expect(store.items.map(({ id }) => id)).toEqual(['archived']);
    expect(store.loading).toBe(false);
  });

  it('that an outdated failure should result into no load error', async () => {
    // given
    const { store, andyProject } = createStore();
    const first = deferred();
    andyProject.GET.mockReturnValueOnce(first.promise).mockResolvedValueOnce(
      listResponse([item('archived', 'ARCHIVED')], 1),
    );
    const firstLoad = store.loadInitial();
    await store.changeFilter('ARCHIVED');

    // when
    first.reject(new Error('network down'));
    await firstLoad;

    // then
    expect(store.loadError).toBe(false);
    expect(store.items).toHaveLength(1);
  });

  it('that a failed response should result into a load error', async () => {
    // given
    const { store, andyProject } = createStore();
    andyProject.GET.mockResolvedValueOnce(failedResponse(500));

    // when
    await store.loadInitial();

    // then
    expect(store.loadError).toBe(true);
    expect(store.loading).toBe(false);
  });

  it('that an unreachable backend should result into a load error that a later load clears', async () => {
    // given
    const { store, andyProject } = createStore();
    andyProject.GET.mockRejectedValueOnce(new Error('network down'));
    await store.loadInitial();
    const errorBefore = store.loadError;

    // when
    await store.loadInitial();

    // then
    expect(errorBefore).toBe(true);
    expect(store.loadError).toBe(false);
  });

  it('that a push signal should result into a refreshed list', () => {
    // given
    const { store, andyProject, push } = createStore();
    store.connect();

    // when
    push.handlers[0]?.onSignal({ id: 'project-1' });

    // then
    expect(andyProject.GET).toHaveBeenCalledTimes(1);
  });

  it('that connecting twice should result into one connection without reload', () => {
    // given
    const { store, andyProject, push } = createStore();

    // when
    store.connect();
    store.connect();
    push.handlers[0]?.onConnected();

    // then
    expect(push.connect).toHaveBeenCalledTimes(1);
    expect(store.connection).toBe('connected');
    expect(andyProject.GET).not.toHaveBeenCalled();
  });

  it('that an interrupted connection should result into a disconnected state and a reload after reconnecting', () => {
    // given
    const { store, andyProject, push } = createStore();
    store.connect();
    push.handlers[0]?.onConnected();

    // when
    push.handlers[0]?.onDisconnected();
    const stateWhileInterrupted = store.connection;
    push.handlers[0]?.onConnected();

    // then
    expect(stateWhileInterrupted).toBe('disconnected');
    expect(store.connection).toBe('connected');
    expect(andyProject.GET).toHaveBeenCalledTimes(1);
  });

  it('that disconnecting should result into a closed connection and an idle state', async () => {
    // given
    const { store, push } = createStore();
    store.connect();

    // when
    await store.disconnect();
    await store.disconnect();

    // then
    expect(push.close).toHaveBeenCalledTimes(1);
    expect(store.connection).toBe('idle');
  });

  it('that a chosen life area should result into requests of this area only', async () => {
    // given
    const { store, andyProject, lifeAreaStore } = createStore();
    lifeAreaStore.changeFilter('WORK');

    // when
    await store.loadInitial();

    // then
    expect(andyProject.GET).toHaveBeenCalledWith('/projects', {
      params: { query: { page: 0, size: 20, status: 'ACTIVE', area: ['WORK'] } },
    });
  });

  it('that another life area while the list is shown should result into reloading it for this area', async () => {
    // given
    const { store, andyProject, lifeAreaStore } = createStore();
    andyProject.GET.mockResolvedValueOnce(listResponse(items(3), 3));
    await store.loadInitial();
    store.connect();

    // when
    lifeAreaStore.changeFilter('WORK');

    // then
    await vi.waitFor(() => {
      expect(andyProject.GET).toHaveBeenLastCalledWith('/projects', {
        params: { query: { page: 0, size: 20, status: 'ACTIVE', area: ['WORK'] } },
      });
    });
    expect(andyProject.GET).toHaveBeenCalledTimes(2);
  });

  it('that another life area while the list is not shown should result into no request', () => {
    // given
    const { andyProject, lifeAreaStore } = createStore();

    // when
    lifeAreaStore.changeFilter('WORK');

    // then
    expect(andyProject.GET).not.toHaveBeenCalled();
  });

  it('that confirming a proposal should result into a request and a reload', async () => {
    // given
    const { store, andyProject } = createStore();
    andyProject.GET.mockResolvedValue(listResponse(items(2), 2));
    await store.loadInitial();
    andyProject.POST.mockResolvedValueOnce({ data: PROJECT, error: undefined, response: new Response() });

    // when
    await store.confirm('project-0');

    // then
    expect(andyProject.POST).toHaveBeenCalledWith('/projects/{id}/confirm', { params: { path: { id: 'project-0' } } });
    expect(andyProject.GET).toHaveBeenCalledTimes(2);
    expect(store.actionError).toBe(false);
  });

  it('that a rejected or failing transition should result into an action error', async () => {
    // given
    const { store, andyProject } = createStore();
    andyProject.POST.mockResolvedValueOnce(failedResponse(409) as never);

    // when
    await store.reject('project-0');
    const afterRejection = store.actionError;
    andyProject.POST.mockRejectedValueOnce(new Error('offline'));
    await store.reject('project-0');

    // then
    expect(afterRejection).toBe(true);
    expect(store.actionError).toBe(true);
    expect(andyProject.POST).toHaveBeenCalledWith('/projects/{id}/reject', { params: { path: { id: 'project-0' } } });
  });

  it('that a succeeding transition after a failed one should result into no action error', async () => {
    // given
    const { store, andyProject } = createStore();
    andyProject.POST.mockResolvedValueOnce(failedResponse(409) as never);
    await store.confirm('project-0');
    andyProject.POST.mockResolvedValueOnce({ data: PROJECT, error: undefined, response: new Response() });

    // when
    await store.confirm('project-0');

    // then
    expect(store.actionError).toBe(false);
  });
});
