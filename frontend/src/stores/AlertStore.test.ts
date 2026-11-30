import { describe, expect, it } from 'vitest';

import type { AlertDto } from '../api';
import { fakeAndyAlertClient, ALERT } from '../test';
import { AlertStore } from './AlertStore';

type TaskResponse = Awaited<ReturnType<ReturnType<typeof fakeAndyAlertClient>['PUT']>>;

function taskResponse(task: AlertDto): TaskResponse {
  return { data: task, error: undefined, response: new Response() };
}

function failedResponse(status: number): TaskResponse {
  return { data: undefined, error: undefined, response: new Response(null, { status }) };
}

function withVersion(version: number): AlertDto {
  return { ...ALERT, audit: { ...ALERT.audit, version } };
}

function createStore(andyAlert = fakeAndyAlertClient()) {
  return { store: new AlertStore(andyAlert.client), andyAlert };
}

async function loadedStore(andyAlert = fakeAndyAlertClient()) {
  const created = createStore(andyAlert);
  await created.store.load('alert-1');
  return created;
}

describe('AlertStore', () => {
  it('that loading an alert should result into the loaded alert', async () => {
    // given
    const { store, andyAlert } = createStore();

    // when
    const loading = store.load('alert-1');
    const stateWhileLoading = store.loadState;
    await loading;

    // then
    expect(stateWhileLoading).toBe('loading');
    expect(andyAlert.GET).toHaveBeenCalledWith('/alerts/{id}', { params: { path: { id: 'alert-1' } } });
    expect(store.id).toBe('alert-1');
    expect(store.alert).toEqual(ALERT);
    expect(store.loadState).toBe('loaded');
  });

  it('that loading an unknown alert should result into not found', async () => {
    // given
    const { store } = createStore(fakeAndyAlertClient(undefined, null));

    // when
    await store.load('unknown');

    // then
    expect(store.alert).toBeNull();
    expect(store.loadState).toBe('notFound');
  });

  it('that a server error while loading should result into a failed load', async () => {
    // given
    const { store, andyAlert } = createStore();
    andyAlert.GET.mockResolvedValueOnce(failedResponse(500));

    // when
    await store.load('alert-1');

    // then
    expect(store.loadState).toBe('failed');
  });

  it('that an unreachable backend while loading should result into a failed load', async () => {
    // given
    const { store, andyAlert } = createStore();
    andyAlert.GET.mockRejectedValueOnce(new Error('network down'));

    // when
    await store.load('alert-1');

    // then
    expect(store.loadState).toBe('failed');
  });

  it('that loading another alert should result into no task of the previous one meanwhile', async () => {
    // given
    const { store, andyAlert } = await loadedStore();
    let resolveSecond: (response: TaskResponse) => void = () => undefined;
    andyAlert.GET.mockReturnValueOnce(new Promise((resolve) => (resolveSecond = resolve)));

    // when
    const loading = store.load('alert-2');
    const taskWhileLoading = store.alert;
    resolveSecond(taskResponse(withVersion(7)));
    await loading;

    // then
    expect(taskWhileLoading).toBeNull();
    expect(store.alert?.audit.version).toBe(7);
  });

  it('that a late answer for a previous alert should result into the latest alert only', async () => {
    // given
    const { store, andyAlert } = createStore();
    let resolveFirst: (response: TaskResponse) => void = () => undefined;
    let rejectOther: (error: Error) => void = () => undefined;
    andyAlert.GET.mockReturnValueOnce(new Promise((resolve) => (resolveFirst = resolve)))
      .mockReturnValueOnce(new Promise((_, reject) => (rejectOther = reject)))
      .mockResolvedValueOnce(taskResponse(withVersion(9)));
    const first = store.load('alert-1');
    const other = store.load('alert-2');
    await store.load('alert-3');

    // when
    resolveFirst(taskResponse(withVersion(1)));
    rejectOther(new Error('network down'));
    await Promise.all([first, other]);

    // then
    expect(store.id).toBe('alert-3');
    expect(store.alert?.audit.version).toBe(9);
    expect(store.loadState).toBe('loaded');
  });

  it('that reloading should result into loading the current alert again', async () => {
    // given
    const { store, andyAlert } = await loadedStore();

    // when
    await store.reload();

    // then
    expect(andyAlert.GET).toHaveBeenCalledTimes(2);
  });

  it('that reloading without alert should result into no request', async () => {
    // given
    const { store, andyAlert } = createStore();

    // when
    await store.reload();

    // then
    expect(andyAlert.GET).not.toHaveBeenCalled();
  });

  it('that acknowledging should result into the acknowledged alert', async () => {
    // given
    const { store, andyAlert } = await loadedStore();
    const completed: AlertDto = { ...withVersion(4), data: { ...ALERT.data, status: 'ACKNOWLEDGED' } };
    andyAlert.POST.mockResolvedValueOnce(taskResponse(completed));

    // when
    const completing = store.acknowledge();
    const changingWhileRunning = store.statusChanging;
    await completing;

    // then
    expect(changingWhileRunning).toBe(true);
    expect(andyAlert.POST).toHaveBeenCalledWith('/alerts/{id}/acknowledge', { params: { path: { id: 'alert-1' } } });
    expect(store.alert?.data.status).toBe('ACKNOWLEDGED');
    expect(store.statusChanging).toBe(false);
  });

  it('that resolving should result into a request to resolve', async () => {
    // given
    const { store, andyAlert } = await loadedStore();

    // when
    await store.resolve();

    // then
    expect(andyAlert.POST).toHaveBeenCalledWith('/alerts/{id}/resolve', { params: { path: { id: 'alert-1' } } });
  });

  it('that reopening should result into a request to reopen', async () => {
    // given
    const { store, andyAlert } = await loadedStore();

    // when
    await store.reopen();

    // then
    expect(andyAlert.POST).toHaveBeenCalledWith('/alerts/{id}/reopen', { params: { path: { id: 'alert-1' } } });
    expect(store.statusError).toBe(false);
  });

  it('that a rejected status change should result into a status error', async () => {
    // given
    const { store, andyAlert } = await loadedStore();
    andyAlert.POST.mockResolvedValueOnce(failedResponse(404));

    // when
    await store.acknowledge();

    // then
    expect(store.statusError).toBe(true);
    expect(store.alert).toEqual(ALERT);
  });

  it('that an unreachable backend while changing the status should result into a status error', async () => {
    // given
    const { store, andyAlert } = await loadedStore();
    andyAlert.POST.mockRejectedValueOnce(new Error('network down'));

    // when
    await store.reopen();

    // then
    expect(store.statusError).toBe(true);
    expect(store.statusChanging).toBe(false);
  });

  it('that changing the status without alert should result into no request', async () => {
    // given
    const { store, andyAlert } = createStore();

    // when
    await store.acknowledge();

    // then
    expect(andyAlert.POST).not.toHaveBeenCalled();
  });

  it('that choosing a project should result into the updated alert', async () => {
    // given
    const { store, andyAlert } = await loadedStore();
    andyAlert.PUT.mockResolvedValueOnce(taskResponse(withVersion(1)));

    // when
    const saved = await store.changeProject('project-1');
    andyAlert.PUT.mockResolvedValueOnce(taskResponse(withVersion(2)));
    await store.changeProject(undefined);

    // then
    expect(saved).toBe(true);
    expect(andyAlert.PUT).toHaveBeenNthCalledWith(1, '/alerts/{id}/project', {
      params: { path: { id: 'alert-1' } },
      body: { projectId: 'project-1' },
    });
    expect(andyAlert.PUT).toHaveBeenNthCalledWith(2, '/alerts/{id}/project', {
      params: { path: { id: 'alert-1' } },
      body: {},
    });
    expect(store.alert?.audit.version).toBe(2);
    expect(store.projectError).toBe(false);
  });

  it('that a rejected or failing project change should result into a project error', async () => {
    // given
    const { store, andyAlert } = await loadedStore();
    andyAlert.PUT.mockResolvedValueOnce(failedResponse(400));

    // when
    const rejected = await store.changeProject('project-1');
    const afterRejection = store.projectError;
    andyAlert.PUT.mockRejectedValueOnce(new Error('offline'));
    const unreachable = await store.changeProject('project-1');

    // then
    expect(rejected).toBe(false);
    expect(afterRejection).toBe(true);
    expect(unreachable).toBe(false);
    expect(store.projectError).toBe(true);
  });

  it('that changing the project without alert should result into no request', async () => {
    // given
    const { store, andyAlert } = createStore();

    // when
    const saved = await store.changeProject('project-1');

    // then
    expect(saved).toBe(false);
    expect(andyAlert.PUT).not.toHaveBeenCalled();
  });

  it('that changing the tags should result into the alert with them', async () => {
    // given
    const { store, andyAlert } = await loadedStore();
    andyAlert.PUT.mockResolvedValueOnce(taskResponse({ ...withVersion(1), data: { ...ALERT.data, tags: ['db'] } }));

    // when
    const saved = await store.changeTags(['db']);

    // then
    expect(saved).toBe(true);
    expect(andyAlert.PUT).toHaveBeenCalledWith('/alerts/{id}/tags', {
      params: { path: { id: 'alert-1' } },
      body: { tags: ['db'] },
    });
    expect(store.alert?.data.tags).toEqual(['db']);
    expect(store.tagsError).toBe(false);
  });

  it('that a rejected or failing tag change should result into a tags error', async () => {
    // given
    const { store, andyAlert } = await loadedStore();
    andyAlert.PUT.mockResolvedValueOnce(failedResponse(400));

    // when
    const rejected = await store.changeTags(['db']);
    const afterRejection = store.tagsError;
    andyAlert.PUT.mockRejectedValueOnce(new Error('offline'));
    const unreachable = await store.changeTags(['db']);

    // then
    expect(rejected).toBe(false);
    expect(afterRejection).toBe(true);
    expect(unreachable).toBe(false);
    expect(store.tagsError).toBe(true);
  });

  it('that changing the tags without alert should result into no request', async () => {
    // given
    const { store, andyAlert } = createStore();

    // when
    const saved = await store.changeTags(['db']);

    // then
    expect(saved).toBe(false);
    expect(andyAlert.PUT).not.toHaveBeenCalled();
  });
});
