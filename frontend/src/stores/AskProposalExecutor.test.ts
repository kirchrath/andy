import { describe, expect, it, vi } from 'vitest';

import type {
  AndyAlertClient,
  AndyAppointmentClient,
  AndyCoreClient,
  AndyNoteClient,
  AndyShoppingClient,
  AndyTaskClient,
  AskProposalDto,
} from '../api';
import { AskProposalExecutor, changedTags } from './AskProposalExecutor';

const AUDIT = { createdDate: '2026-11-20T10:00:00Z', lastModifiedDate: '2026-11-21T10:00:00Z', version: 7 };

function reply(data: unknown, status = 200) {
  return Promise.resolve({
    data: status < 400 ? data : undefined,
    error: undefined,
    response: new Response(null, { status }),
  });
}

function setup(overrides: { get?: unknown; getStatus?: number; putStatus?: number } = {}) {
  const get = vi.fn<(path?: string, init?: unknown) => ReturnType<typeof reply>>(() =>
    reply(overrides.get, overrides.getStatus),
  );
  const put = vi.fn<(path?: string, init?: unknown) => ReturnType<typeof reply>>(() => reply({}, overrides.putStatus));
  const post = vi.fn<(path?: string, init?: unknown) => ReturnType<typeof reply>>(() => reply({}, overrides.putStatus));
  const client = { GET: get, PUT: put, POST: post };
  const executor = new AskProposalExecutor({
    core: client as unknown as AndyCoreClient,
    task: client as unknown as AndyTaskClient,
    note: client as unknown as AndyNoteClient,
    appointment: client as unknown as AndyAppointmentClient,
    alert: client as unknown as AndyAlertClient,
    shopping: client as unknown as AndyShoppingClient,
  });
  return { executor, get, put, post };
}

const TASK = {
  data: {
    title: 'Pay',
    description: 'Bill',
    dueDate: '2026-12-01T10:00:00Z',
    priority: 'HIGH',
    projectId: 'p1',
    tags: ['Tax', 'home'],
  },
  audit: AUDIT,
};

describe('changedTags', () => {
  it('that tags should be removed and added ignoring case without duplicates', () => {
    // when / then
    expect(changedTags(['Tax', 'home'], [' new ', 'TAX', 'new', ''], ['HOME'])).toEqual(['Tax', 'new']);
    expect(changedTags([], [], ['x'])).toEqual([]);
  });
});

describe('AskProposalExecutor', () => {
  it('that creating should send the sentence like the quick input, with the area and the project', async () => {
    // given
    const { executor, post } = setup();

    // when
    const result = await executor.execute({ type: 'CREATE', text: 'Call the tax adviser', projectId: 'p1' }, 'WORK');
    const without = await executor.execute({ type: 'CREATE' }, 'PERSONAL');

    // then
    expect(result).toEqual({ ok: true, path: '/' });
    expect(post).toHaveBeenNthCalledWith(1, '/inbound-events/manual', {
      body: { text: 'Call the tax adviser', area: 'WORK', projectId: 'p1' },
    });
    expect(post).toHaveBeenNthCalledWith(2, '/inbound-events/manual', { body: { text: '', area: 'PERSONAL' } });
    expect(without).toEqual({ ok: true, path: '/' });
  });

  it('that a refused sentence should fail without conflict', async () => {
    // given
    const { executor } = setup({ putStatus: 400 });

    // when / then
    expect(await executor.execute({ type: 'CREATE', text: 'x' }, 'WORK')).toEqual({ ok: false, conflict: false });
  });

  it('that completing and reopening a task should call its endpoints and point to the task', async () => {
    // given
    const { executor, post } = setup();

    // when
    const complete = await executor.execute({ type: 'COMPLETE_TASK', elementId: 't 1' }, 'WORK');
    const reopen = await executor.execute({ type: 'REOPEN_TASK', elementId: 't1' }, 'WORK');

    // then
    expect(complete).toEqual({ ok: true, path: '/tasks/t%201' });
    expect(reopen).toEqual({ ok: true, path: '/tasks/t1' });
    expect(post).toHaveBeenNthCalledWith(1, '/tasks/{id}/complete', { params: { path: { id: 't 1' } } });
    expect(post).toHaveBeenNthCalledWith(2, '/tasks/{id}/reopen', { params: { path: { id: 't1' } } });
  });

  it('that a task that cannot be completed should fail, with a conflict on 409', async () => {
    // given
    const failing = setup({ putStatus: 500 });
    const conflicting = setup({ putStatus: 409 });

    // when / then
    expect(await failing.executor.execute({ type: 'COMPLETE_TASK', elementId: 't1' }, 'WORK')).toEqual({
      ok: false,
      conflict: false,
    });
    expect(await conflicting.executor.execute({ type: 'REOPEN_TASK', elementId: 't1' }, 'WORK')).toEqual({
      ok: false,
      conflict: true,
    });
  });

  it('that changing the tags of a task should save the loaded task with the new tags and its version', async () => {
    // given
    const { executor, get, put } = setup({ get: TASK });

    // when
    const result = await executor.execute(
      { type: 'CHANGE_TAGS', elementId: 't1', elementKind: 'TASK', addTags: ['new'], removeTags: ['home'] },
      'WORK',
    );

    // then
    expect(result).toEqual({ ok: true, path: '/tasks/t1' });
    expect(get).toHaveBeenCalledWith('/tasks/{id}', { params: { path: { id: 't1' } } });
    expect(put).toHaveBeenCalledWith('/tasks/{id}', {
      params: { path: { id: 't1' } },
      body: {
        title: 'Pay',
        description: 'Bill',
        dueDate: '2026-12-01T10:00:00Z',
        priority: 'HIGH',
        projectId: 'p1',
        tags: ['Tax', 'new'],
        version: 7,
      },
    });
  });

  it('that changing the project of a task should keep its tags and set or remove the project', async () => {
    // given
    const { executor, put } = setup({ get: { data: { title: 'Pay', priority: 'LOW', tags: ['a'] }, audit: AUDIT } });

    // when
    await executor.execute({ type: 'SET_PROJECT', elementId: 't1', elementKind: 'TASK', projectId: 'p2' }, 'WORK');
    await executor.execute({ type: 'SET_PROJECT', elementId: 't1', elementKind: 'TASK' }, 'WORK');

    // then
    expect(put).toHaveBeenNthCalledWith(1, '/tasks/{id}', {
      params: { path: { id: 't1' } },
      body: { title: 'Pay', priority: 'LOW', projectId: 'p2', tags: ['a'], version: 7 },
    });
    expect(put).toHaveBeenNthCalledWith(2, '/tasks/{id}', {
      params: { path: { id: 't1' } },
      body: { title: 'Pay', priority: 'LOW', tags: ['a'], version: 7 },
    });
  });

  it('that changing a note should save its title, summary, tags and project again', async () => {
    // given
    const { executor, put } = setup({
      get: { data: { title: 'Idea', summary: 'S', projectId: 'p1', tags: ['a'] }, audit: AUDIT },
    });

    // when
    const tags = await executor.execute(
      { type: 'CHANGE_TAGS', elementId: 'n1', elementKind: 'NOTE', addTags: ['b'] },
      'WORK',
    );
    const project = await executor.execute(
      { type: 'SET_PROJECT', elementId: 'n1', elementKind: 'NOTE', projectId: 'p2' },
      'WORK',
    );

    // then
    expect(tags).toEqual({ ok: true, path: '/notes/n1' });
    expect(project).toEqual({ ok: true, path: '/notes/n1' });
    expect(put).toHaveBeenNthCalledWith(1, '/notes/{id}', {
      params: { path: { id: 'n1' } },
      body: { title: 'Idea', summary: 'S', projectId: 'p1', tags: ['a', 'b'], version: 7 },
    });
    expect(put).toHaveBeenNthCalledWith(2, '/notes/{id}', {
      params: { path: { id: 'n1' } },
      body: { title: 'Idea', summary: 'S', projectId: 'p2', tags: ['a'], version: 7 },
    });
  });

  it('that changing an appointment should save all its fields again', async () => {
    // given
    const full = {
      data: {
        title: 'Dentist',
        start: 'S',
        end: 'E',
        allDay: false,
        location: 'Office',
        description: 'D',
        projectId: 'p1',
        tags: ['a'],
      },
      audit: AUDIT,
    };
    const minimal = { data: { title: 'Dentist', start: 'S', allDay: true, tags: [] }, audit: AUDIT };
    const withAll = setup({ get: full });
    const withMinimum = setup({ get: minimal });

    // when
    const result = await withAll.executor.execute(
      { type: 'CHANGE_TAGS', elementId: 'a1', elementKind: 'APPOINTMENT', removeTags: ['a'] },
      'WORK',
    );
    await withMinimum.executor.execute(
      { type: 'SET_PROJECT', elementId: 'a1', elementKind: 'APPOINTMENT', projectId: 'p2' },
      'WORK',
    );

    // then
    expect(result).toEqual({ ok: true, path: '/calendar/a1' });
    expect(withAll.put).toHaveBeenCalledWith('/appointments/{id}', {
      params: { path: { id: 'a1' } },
      body: {
        title: 'Dentist',
        start: 'S',
        end: 'E',
        allDay: false,
        location: 'Office',
        description: 'D',
        projectId: 'p1',
        tags: [],
        version: 7,
      },
    });
    expect(withMinimum.put).toHaveBeenCalledWith('/appointments/{id}', {
      params: { path: { id: 'a1' } },
      body: { title: 'Dentist', start: 'S', allDay: true, projectId: 'p2', tags: [], version: 7 },
    });
  });

  it('that changing the tags of an alert should use its tags endpoint and the project its project endpoint', async () => {
    // given
    const { executor, get, put } = setup({ get: { data: { tags: ['a', 'b'] }, audit: AUDIT } });

    // when
    const tags = await executor.execute(
      { type: 'CHANGE_TAGS', elementId: 'x1', elementKind: 'ALERT', removeTags: ['a'] },
      'WORK',
    );
    const project = await executor.execute(
      { type: 'SET_PROJECT', elementId: 'x1', elementKind: 'ALERT', projectId: 'p2' },
      'WORK',
    );
    const removed = await executor.execute({ type: 'SET_PROJECT', elementId: 'x1', elementKind: 'ALERT' }, 'WORK');

    // then
    expect(tags).toEqual({ ok: true, path: '/alerts/x1' });
    expect(project).toEqual({ ok: true, path: '/alerts/x1' });
    expect(removed).toEqual({ ok: true, path: '/alerts/x1' });
    expect(get).toHaveBeenCalledTimes(1);
    expect(put).toHaveBeenNthCalledWith(1, '/alerts/{id}/tags', {
      params: { path: { id: 'x1' } },
      body: { tags: ['b'] },
    });
    expect(put).toHaveBeenNthCalledWith(2, '/alerts/{id}/project', {
      params: { path: { id: 'x1' } },
      body: { projectId: 'p2' },
    });
    expect(put).toHaveBeenNthCalledWith(3, '/alerts/{id}/project', { params: { path: { id: 'x1' } }, body: {} });
  });

  it('that buying and reopening an item should call its endpoints and point to the item', async () => {
    // given
    const { executor, post } = setup();

    // when
    const bought = await executor.execute({ type: 'BUY_SHOPPING_ITEM', elementId: 'i1' }, 'WORK');
    const reopened = await executor.execute({ type: 'REOPEN_SHOPPING_ITEM', elementId: 'i1' }, 'WORK');
    const incomplete = await executor.execute({ type: 'BUY_SHOPPING_ITEM' }, 'WORK');

    // then
    expect(bought).toEqual({ ok: true, path: '/shopping/i1' });
    expect(reopened).toEqual({ ok: true, path: '/shopping/i1' });
    expect(incomplete).toEqual({ ok: false, conflict: false });
    expect(post).toHaveBeenNthCalledWith(1, '/shopping-items/{id}/buy', { params: { path: { id: 'i1' } } });
    expect(post).toHaveBeenNthCalledWith(2, '/shopping-items/{id}/reopen', { params: { path: { id: 'i1' } } });
    expect(
      await setup({ putStatus: 409 }).executor.execute({ type: 'BUY_SHOPPING_ITEM', elementId: 'i1' }, 'WORK'),
    ).toEqual({ ok: false, conflict: true });
  });

  it('that changing the project of an item should save its fields again with the new project', async () => {
    // given
    const full = {
      data: { name: 'Milk', quantity: 2, unit: 'l', category: 'Dairy', note: 'organic', projectId: 'p1' },
      audit: AUDIT,
    };
    const { executor, put } = setup({ get: full });
    const bare = setup({ get: { data: { name: 'Salt' }, audit: AUDIT } });

    // when
    const project = await executor.execute(
      { type: 'SET_PROJECT', elementId: 'i1', elementKind: 'SHOPPING_ITEM', projectId: 'p2' },
      'WORK',
    );
    await bare.executor.execute({ type: 'SET_PROJECT', elementId: 'i1', elementKind: 'SHOPPING_ITEM' }, 'WORK');
    const missing = await setup({ getStatus: 404 }).executor.execute(
      { type: 'SET_PROJECT', elementId: 'i1', elementKind: 'SHOPPING_ITEM' },
      'WORK',
    );
    const conflict = await setup({ get: full, putStatus: 409 }).executor.execute(
      { type: 'SET_PROJECT', elementId: 'i1', elementKind: 'SHOPPING_ITEM' },
      'WORK',
    );

    // then
    expect(project).toEqual({ ok: true, path: '/shopping/i1' });
    expect(put).toHaveBeenCalledWith('/shopping-items/{id}', {
      params: { path: { id: 'i1' } },
      body: { name: 'Milk', quantity: 2, unit: 'l', category: 'Dairy', note: 'organic', projectId: 'p2', version: 7 },
    });
    expect(bare.put).toHaveBeenCalledWith('/shopping-items/{id}', {
      params: { path: { id: 'i1' } },
      body: { name: 'Salt', version: 7 },
    });
    expect(missing).toEqual({ ok: false, conflict: false });
    expect(conflict).toEqual({ ok: false, conflict: true });
  });

  it('that an element that cannot be loaded or saved should fail, with a conflict on 409', async () => {
    // given
    const kinds = ['TASK', 'NOTE', 'APPOINTMENT', 'ALERT'] as const;
    const results = [];

    // when
    for (const elementKind of kinds) {
      const proposal: AskProposalDto = { type: 'CHANGE_TAGS', elementId: 'e1', elementKind, addTags: ['x'] };
      results.push(await setup({ getStatus: 404 }).executor.execute(proposal, 'WORK'));
      results.push(
        await setup({
          get: {
            data: { title: 'T', summary: 'S', start: 'S', allDay: false, priority: 'LOW', tags: [] },
            audit: AUDIT,
          },
          putStatus: 409,
        }).executor.execute(proposal, 'WORK'),
      );
    }
    const projectOfAlert = await setup({ putStatus: 500 }).executor.execute(
      { type: 'SET_PROJECT', elementId: 'e1', elementKind: 'ALERT' },
      'WORK',
    );

    // then
    expect(results.filter((result) => !result.ok && !result.conflict)).toHaveLength(4);
    expect(results.filter((result) => !result.ok && result.conflict)).toHaveLength(4);
    expect(projectOfAlert).toEqual({ ok: false, conflict: false });
  });

  it('that incomplete proposals and thrown errors should fail', async () => {
    // given
    const { executor, post } = setup();
    post.mockRejectedValueOnce(new Error('down'));

    // when
    const results = [
      await executor.execute({ type: 'COMPLETE_TASK' }, 'WORK'),
      await executor.execute({ type: 'CHANGE_TAGS', elementId: 'e1' }, 'WORK'),
      await executor.execute({ type: 'SET_PROJECT', elementKind: 'TASK' }, 'WORK'),
      await executor.execute({ type: 'SET_PROJECT', elementId: 'e1', elementKind: 'PROJECT' }, 'WORK'),
      await executor.execute({ type: 'CREATE', text: 'x' }, 'WORK'),
    ];

    // then
    expect(results).toEqual(Array.from({ length: 5 }, () => ({ ok: false, conflict: false })));
  });
});
