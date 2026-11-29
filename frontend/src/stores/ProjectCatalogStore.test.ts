import { describe, expect, it } from 'vitest';

import type { ProjectListItemDto } from '../api';
import { fakeLunaProjectClient, fakePushConnector, PROJECT_ITEM } from '../test';
import { ProjectCatalogStore } from './ProjectCatalogStore';

const ARCHIVED: ProjectListItemDto = { ...PROJECT_ITEM, id: 'archived', name: 'Taxes', status: 'ARCHIVED' };
const PROPOSED: ProjectListItemDto = {
  ...PROJECT_ITEM,
  id: 'proposed',
  name: 'Relaunch',
  status: 'PROPOSED',
  area: 'WORK',
};
const REJECTED: ProjectListItemDto = { ...PROJECT_ITEM, id: 'rejected', name: 'Gone', status: 'REJECTED' };

function createStore(items: ProjectListItemDto[] = [PROJECT_ITEM, ARCHIVED, PROPOSED, REJECTED]) {
  const lunaProject = fakeLunaProjectClient({ items, totalPages: 1, totalCount: items.length });
  const push = fakePushConnector();
  return { store: new ProjectCatalogStore(lunaProject.client, push.connect), lunaProject, push };
}

describe('ProjectCatalogStore', () => {
  it('that refreshing should result into all projects except the rejected ones', async () => {
    // given
    const { store, lunaProject } = createStore();

    // when
    await store.refresh();

    // then
    expect(lunaProject.GET).toHaveBeenCalledWith('/projects', { params: { query: { page: 0, size: 100 } } });
    expect(store.projects.map(({ id }) => id)).toEqual(['project-1', 'archived', 'proposed']);
  });

  it('that asking for selectable projects should result into the active projects of the area', async () => {
    // given
    const { store } = createStore();
    await store.refresh();

    // when / then
    expect(store.selectableIn('PERSONAL').map(({ id }) => id)).toEqual(['project-1']);
    expect(store.selectableIn('WORK')).toEqual([]);
  });

  it('that asking for suggestions should result into the proposals of the given areas', async () => {
    // given
    const { store } = createStore();
    await store.refresh();

    // when / then
    expect(store.suggestionsIn(['WORK']).map(({ id }) => id)).toEqual(['proposed']);
    expect(store.suggestionsIn(['PERSONAL'])).toEqual([]);
  });

  it('that asking for the name of a project should result into its name or nothing', async () => {
    // given
    const { store } = createStore();
    await store.refresh();

    // when / then
    expect(store.nameOf('archived')).toBe('Taxes');
    expect(store.nameOf('unknown')).toBeUndefined();
    expect(store.nameOf(undefined)).toBeUndefined();
  });

  it('that a failing or unreachable backend while refreshing should result into the projects staying', async () => {
    // given
    const { store, lunaProject } = createStore();
    await store.refresh();
    lunaProject.GET.mockResolvedValueOnce({
      data: undefined,
      error: undefined,
      response: new Response(null, { status: 500 }),
    });
    lunaProject.GET.mockRejectedValueOnce(new Error('offline'));

    // when
    await store.refresh();
    await store.refresh();

    // then
    expect(store.projects).toHaveLength(3);
  });

  it('that starting should result into loading and a reload on every push signal and connection', async () => {
    // given
    const { store, lunaProject, push } = createStore();

    // when
    store.start();
    store.start();
    await Promise.resolve();
    const [handlers] = push.handlers;
    handlers?.onSignal({ id: 'project-1' });
    handlers?.onConnected();
    handlers?.onDisconnected();

    // then
    expect(push.connect).toHaveBeenCalledTimes(1);
    expect(lunaProject.GET).toHaveBeenCalledTimes(4);
  });

  it('that stopping should result into a closed connection', async () => {
    // given
    const { store, push } = createStore();
    store.start();

    // when
    await store.stop();
    await store.stop();

    // then
    expect(push.close).toHaveBeenCalledTimes(1);
  });
});
