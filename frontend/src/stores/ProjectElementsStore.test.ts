import { describe, expect, it } from 'vitest';

import { fakeLunaAlertClient, fakeLunaAppointmentClient, fakeLunaNoteClient, fakeLunaTaskClient } from '../test';
import { ProjectElementsStore } from './ProjectElementsStore';

function page(title: string, total: number) {
  return { items: [{ id: `${title}-1`, title, extra: true }], totalPages: 1, totalCount: total } as never;
}

function createStore() {
  const task = fakeLunaTaskClient(page('Task', 12));
  const appointment = fakeLunaAppointmentClient(page('Appointment', 1));
  const note = fakeLunaNoteClient(page('Note', 2));
  const alert = fakeLunaAlertClient(page('Alert', 0));
  return {
    store: new ProjectElementsStore(task.client, appointment.client, note.client, alert.client),
    task,
    appointment,
    note,
    alert,
  };
}

describe('ProjectElementsStore', () => {
  it('that loading should result into the elements of the project in four groups', async () => {
    // given
    const { store, task, appointment, note, alert } = createStore();

    // when
    await store.load('project-1');

    // then
    const query = { page: 0, size: 10, project: 'project-1' };
    expect(task.GET).toHaveBeenCalledWith('/tasks', { params: { query } });
    expect(appointment.GET).toHaveBeenCalledWith('/appointments', { params: { query: { ...query, period: 'ALL' } } });
    expect(note.GET).toHaveBeenCalledWith('/notes', { params: { query } });
    expect(alert.GET).toHaveBeenCalledWith('/alerts', { params: { query } });
    expect(store.groups.tasks).toEqual({ items: [{ id: 'Task-1', title: 'Task' }], totalCount: 12 });
    expect(store.groups.appointments.totalCount).toBe(1);
    expect(store.groups.notes.totalCount).toBe(2);
    expect(store.groups.alerts.totalCount).toBe(0);
    expect(store.loadError).toBe(false);
  });

  it('that a failing service while loading should result into a load error', async () => {
    // given
    const { store, note } = createStore();
    note.GET.mockResolvedValueOnce({
      data: undefined,
      error: undefined,
      response: new Response(null, { status: 500 }),
    });

    // when
    await store.load('project-1');

    // then
    expect(store.loadError).toBe(true);
    expect(store.groups.tasks.totalCount).toBe(0);
  });

  it('that an unreachable service while loading should result into a load error', async () => {
    // given
    const { store, task } = createStore();
    task.GET.mockRejectedValueOnce(new Error('offline'));

    // when
    await store.load('project-1');

    // then
    expect(store.loadError).toBe(true);
  });

  it('that a late answer for a previous project should result into the latest project only', async () => {
    // given
    const { store, task } = createStore();
    let resolveFirst: (value: unknown) => void = () => undefined;
    task.GET.mockReturnValueOnce(new Promise((resolve) => (resolveFirst = resolve)) as never);

    // when
    const first = store.load('first');
    await store.load('second');
    resolveFirst({ data: undefined, error: undefined, response: new Response(null, { status: 500 }) });
    await first;
    task.GET.mockRejectedValueOnce(new Error('late'));

    // then
    expect(store.loadError).toBe(false);
    expect(store.groups.tasks.totalCount).toBe(12);
  });

  it('that a failure for a previous project should result into no error for the latest project', async () => {
    // given
    const { store, task } = createStore();
    let rejectFirst: (reason: Error) => void = () => undefined;
    task.GET.mockReturnValueOnce(new Promise((_, reject) => (rejectFirst = reject)) as never);

    // when
    const first = store.load('first');
    await store.load('second');
    rejectFirst(new Error('late'));
    await first;

    // then
    expect(store.loadError).toBe(false);
  });
});
