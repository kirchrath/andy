import { describe, expect, it } from 'vitest';

import type { ProjectDto } from '../api';
import { fakeAndyProjectClient, PROJECT } from '../test';
import { ProjectStore } from './ProjectStore';

type TaskResponse = Awaited<ReturnType<ReturnType<typeof fakeAndyProjectClient>['PUT']>>;

const CHANGES = { name: 'Move 2026', description: 'Flat in Bonn' } as const;

function taskResponse(task: ProjectDto): TaskResponse {
  return { data: task, error: undefined, response: new Response() };
}

function failedResponse(status: number): TaskResponse {
  return { data: undefined, error: undefined, response: new Response(null, { status }) };
}

function withVersion(version: number): ProjectDto {
  return { ...PROJECT, audit: { ...PROJECT.audit, version } };
}

function createStore(andyProject = fakeAndyProjectClient()) {
  return { store: new ProjectStore(andyProject.client), andyProject };
}

async function loadedStore(andyProject = fakeAndyProjectClient()) {
  const created = createStore(andyProject);
  await created.store.load('project-1');
  return created;
}

describe('ProjectStore', () => {
  it('that loading a project should result into the loaded project', async () => {
    // given
    const { store, andyProject } = createStore();

    // when
    const loading = store.load('project-1');
    const stateWhileLoading = store.loadState;
    await loading;

    // then
    expect(stateWhileLoading).toBe('loading');
    expect(andyProject.GET).toHaveBeenCalledWith('/projects/{id}', { params: { path: { id: 'project-1' } } });
    expect(store.id).toBe('project-1');
    expect(store.project).toEqual(PROJECT);
    expect(store.loadState).toBe('loaded');
  });

  it('that loading an unknown project should result into not found', async () => {
    // given
    const { store } = createStore(fakeAndyProjectClient(undefined, null));

    // when
    await store.load('unknown');

    // then
    expect(store.project).toBeNull();
    expect(store.loadState).toBe('notFound');
  });

  it('that a server error while loading should result into a failed load', async () => {
    // given
    const { store, andyProject } = createStore();
    andyProject.GET.mockResolvedValueOnce(failedResponse(500));

    // when
    await store.load('project-1');

    // then
    expect(store.loadState).toBe('failed');
  });

  it('that an unreachable backend while loading should result into a failed load', async () => {
    // given
    const { store, andyProject } = createStore();
    andyProject.GET.mockRejectedValueOnce(new Error('network down'));

    // when
    await store.load('project-1');

    // then
    expect(store.loadState).toBe('failed');
  });

  it('that loading another project should result into no task of the previous one meanwhile', async () => {
    // given
    const { store, andyProject } = await loadedStore();
    let resolveSecond: (response: TaskResponse) => void = () => undefined;
    andyProject.GET.mockReturnValueOnce(new Promise((resolve) => (resolveSecond = resolve)));

    // when
    const loading = store.load('project-2');
    const taskWhileLoading = store.project;
    resolveSecond(taskResponse(withVersion(7)));
    await loading;

    // then
    expect(taskWhileLoading).toBeNull();
    expect(store.project?.audit.version).toBe(7);
  });

  it('that a late answer for a previous project should result into the latest project only', async () => {
    // given
    const { store, andyProject } = createStore();
    let resolveFirst: (response: TaskResponse) => void = () => undefined;
    let rejectOther: (error: Error) => void = () => undefined;
    andyProject.GET.mockReturnValueOnce(new Promise((resolve) => (resolveFirst = resolve)))
      .mockReturnValueOnce(new Promise((_, reject) => (rejectOther = reject)))
      .mockResolvedValueOnce(taskResponse(withVersion(9)));
    const first = store.load('project-1');
    const other = store.load('project-2');
    await store.load('project-3');

    // when
    resolveFirst(taskResponse(withVersion(1)));
    rejectOther(new Error('network down'));
    await Promise.all([first, other]);

    // then
    expect(store.id).toBe('project-3');
    expect(store.project?.audit.version).toBe(9);
    expect(store.loadState).toBe('loaded');
  });

  it('that reloading should result into loading the current project again', async () => {
    // given
    const { store, andyProject } = await loadedStore();

    // when
    await store.reload();

    // then
    expect(andyProject.GET).toHaveBeenCalledTimes(2);
  });

  it('that reloading without project should result into no request', async () => {
    // given
    const { store, andyProject } = createStore();

    // when
    await store.reload();

    // then
    expect(andyProject.GET).not.toHaveBeenCalled();
  });

  it('that saving changes should result into an update with the loaded version', async () => {
    // given
    const { store, andyProject } = await loadedStore();
    andyProject.PUT.mockResolvedValueOnce(taskResponse(withVersion(4)));

    // when
    const saving = store.save(CHANGES);
    const savingWhileRunning = store.saving;
    const saved = await saving;

    // then
    expect(savingWhileRunning).toBe(true);
    expect(saved).toBe(true);
    expect(andyProject.PUT).toHaveBeenCalledWith('/projects/{id}', {
      params: { path: { id: 'project-1' } },
      body: { ...CHANGES, version: 2 },
    });
    expect(store.project?.audit.version).toBe(4);
    expect(store.saving).toBe(false);
    expect(store.saveError).toBeNull();
  });

  it.each([
    [409, 'conflict'],
    [400, 'invalid'],
    [500, 'failed'],
  ] as const)('that a status %i while saving should result into the save error %s', async (status, error) => {
    // given
    const { store, andyProject } = await loadedStore();
    andyProject.PUT.mockResolvedValueOnce(failedResponse(status));

    // when
    const saved = await store.save(CHANGES);

    // then
    expect(saved).toBe(false);
    expect(store.saveError).toBe(error);
    expect(store.project).toEqual(PROJECT);
  });

  it('that an unreachable backend while saving should result into a failed save', async () => {
    // given
    const { store, andyProject } = await loadedStore();
    andyProject.PUT.mockRejectedValueOnce(new Error('network down'));

    // when
    const saved = await store.save(CHANGES);

    // then
    expect(saved).toBe(false);
    expect(store.saveError).toBe('failed');
  });

  it('that saving without loaded project should result into no request', async () => {
    // given
    const { store, andyProject } = createStore(fakeAndyProjectClient(undefined, null));
    await store.load('unknown');

    // when
    const saved = await store.save(CHANGES);
    const savedWithoutId = await createStore(andyProject).store.save(CHANGES);

    // then
    expect(saved).toBe(false);
    expect(savedWithoutId).toBe(false);
    expect(andyProject.PUT).not.toHaveBeenCalled();
  });

  it('that archiving should result into the archived project', async () => {
    // given
    const { store, andyProject } = await loadedStore();
    const completed: ProjectDto = { ...withVersion(4), data: { ...PROJECT.data, status: 'ARCHIVED' } };
    andyProject.POST.mockResolvedValueOnce(taskResponse(completed));

    // when
    const completing = store.archive();
    const changingWhileRunning = store.statusChanging;
    await completing;

    // then
    expect(changingWhileRunning).toBe(true);
    expect(andyProject.POST).toHaveBeenCalledWith('/projects/{id}/archive', { params: { path: { id: 'project-1' } } });
    expect(store.project?.data.status).toBe('ARCHIVED');
    expect(store.statusChanging).toBe(false);
  });

  it('that reactivating should result into a request to reactivate', async () => {
    // given
    const { store, andyProject } = await loadedStore();

    // when
    await store.reactivate();

    // then
    expect(andyProject.POST).toHaveBeenCalledWith('/projects/{id}/reactivate', {
      params: { path: { id: 'project-1' } },
    });
    expect(store.statusError).toBe(false);
  });

  it('that a rejected status change should result into a status error', async () => {
    // given
    const { store, andyProject } = await loadedStore();
    andyProject.POST.mockResolvedValueOnce(failedResponse(404));

    // when
    await store.archive();

    // then
    expect(store.statusError).toBe(true);
    expect(store.project).toEqual(PROJECT);
  });

  it('that an unreachable backend while changing the status should result into a status error', async () => {
    // given
    const { store, andyProject } = await loadedStore();
    andyProject.POST.mockRejectedValueOnce(new Error('network down'));

    // when
    await store.reactivate();

    // then
    expect(store.statusError).toBe(true);
    expect(store.statusChanging).toBe(false);
  });

  it('that changing the status without project should result into no request', async () => {
    // given
    const { store, andyProject } = createStore();

    // when
    await store.archive();

    // then
    expect(andyProject.POST).not.toHaveBeenCalled();
  });

  it('that creating a project should result into its id and a request with the new data', async () => {
    // given
    const { store, andyProject } = createStore();
    andyProject.POST.mockResolvedValueOnce({
      data: { id: 'new-id' },
      error: undefined,
      response: new Response(),
    } as never);
    const project = { name: 'Move', description: 'Flat', area: 'PERSONAL' } as const;

    // when
    const id = await store.create(project);

    // then
    expect(id).toBe('new-id');
    expect(andyProject.POST).toHaveBeenCalledWith('/projects', { body: project });
    expect(store.saving).toBe(false);
    expect(store.saveError).toBeNull();
  });

  it('that creating a project with a taken name or invalid data should result into a save error', async () => {
    // given
    const { store, andyProject } = createStore();
    andyProject.POST.mockResolvedValueOnce(failedResponse(409)).mockResolvedValueOnce(failedResponse(400));
    const project = { name: 'Move', area: 'PERSONAL' } as const;

    // when
    const taken = await store.create(project);
    const takenError = store.saveError;
    const invalid = await store.create(project);

    // then
    expect(taken).toBeNull();
    expect(takenError).toBe('conflict');
    expect(invalid).toBeNull();
    expect(store.saveError).toBe('invalid');
  });

  it('that an unreachable backend while creating should result into a failed save', async () => {
    // given
    const { store, andyProject } = createStore();
    andyProject.POST.mockRejectedValueOnce(new Error('offline'));

    // when
    const id = await store.create({ name: 'Move', area: 'WORK' });

    // then
    expect(id).toBeNull();
    expect(store.saveError).toBe('failed');
    expect(store.saving).toBe(false);
  });

  it('that confirming and rejecting should result into requests to the matching endpoints', async () => {
    // given
    const { store, andyProject } = await loadedStore();

    // when
    await store.confirm();
    await store.reject();

    // then
    expect(andyProject.POST).toHaveBeenCalledWith('/projects/{id}/confirm', { params: { path: { id: 'project-1' } } });
    expect(andyProject.POST).toHaveBeenCalledWith('/projects/{id}/reject', { params: { path: { id: 'project-1' } } });
  });
});
