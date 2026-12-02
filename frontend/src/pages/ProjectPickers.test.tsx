import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';

import type { ProjectListDto } from '../api';
import { ALERT, APPOINTMENT, fakeRootStore, NOTE, renderApp, TASK } from '../test';

/** Projects for the selections: two of the personal area (one archived), one of the work area. */
const PROJECTS: ProjectListDto = {
  totalPages: 1,
  totalCount: 4,
  items: [
    { id: 'move', name: 'Move', status: 'ACTIVE', area: 'PERSONAL', createdDate: '2026-11-20T10:00:00Z' },
    { id: 'taxes', name: 'Taxes', status: 'ARCHIVED', area: 'PERSONAL', createdDate: '2026-11-20T10:00:00Z' },
    { id: 'relaunch', name: 'Relaunch', status: 'ACTIVE', area: 'WORK', createdDate: '2026-11-20T10:00:00Z' },
    { id: 'idea', name: 'Idea', status: 'PROPOSED', area: 'PERSONAL', createdDate: '2026-11-20T10:00:00Z' },
  ],
};

function optionNames(select: HTMLElement): string[] {
  return within(select)
    .getAllByRole('option')
    .map((option) => option.textContent);
}

describe('project filter and mark of the lists', () => {
  it('that choosing a project in the task list should result into the tasks of this project with a mark', async () => {
    // given
    const taskList = {
      totalPages: 1,
      totalCount: 1,
      items: [
        {
          id: 'boxes',
          area: 'PERSONAL',
          tags: [],
          title: 'Order boxes',
          priority: 'NORMAL',
          status: 'OPEN',
          edited: false,
          projectId: 'move',
        },
      ],
    } as never;
    const fakes = fakeRootStore(undefined, { taskList, projectList: PROJECTS });
    await renderApp('/tasks', { rootStore: fakes.rootStore });
    const filter = await screen.findByRole('combobox', { name: 'Projekt' });

    // when
    await userEvent.selectOptions(filter, 'Move');

    // then
    expect(optionNames(filter)).toEqual(['Alle Projekte', 'Move', 'Taxes', 'Relaunch']);
    expect(fakes.andyTask.GET).toHaveBeenLastCalledWith('/tasks', {
      params: { query: { page: 0, size: 20, status: 'OPEN', project: 'move' } },
    });
    expect(await screen.findByText('Move', { selector: '.project-tag span' })).toBeInTheDocument();

    // when
    await userEvent.selectOptions(filter, 'Alle Projekte');

    // then
    expect(fakes.andyTask.GET).toHaveBeenLastCalledWith('/tasks', {
      params: { query: { page: 0, size: 20, status: 'OPEN' } },
    });
  });

  it('that a project chosen earlier should result into an option even if it is not offered any more', async () => {
    // given
    const fakes = fakeRootStore(undefined, { projectList: PROJECTS });
    await renderApp('/tasks', { rootStore: fakes.rootStore });
    const filter = await screen.findByRole('combobox', { name: 'Projekt' });

    // when
    await fakes.rootStore.taskListStore.changeProject('gone');

    // then
    expect(await within(filter).findByRole('option', { name: 'gone' })).toBeInTheDocument();
  });

  it('that the filters of notes, alerts and appointments should result into reloads for the project', async () => {
    // given
    const fakes = fakeRootStore(undefined, { projectList: PROJECTS });

    // when
    await renderApp('/notes', { rootStore: fakes.rootStore });
    await userEvent.selectOptions(await screen.findByRole('combobox', { name: 'Projekt' }), 'Move');

    // then
    expect(fakes.andyNote.GET).toHaveBeenLastCalledWith('/notes', {
      params: { query: { page: 0, size: 20, status: 'ACTIVE', project: 'move' } },
    });
  });

  it('that the filter of the contracts should result into a reload for the project', async () => {
    // given
    const fakes = fakeRootStore(undefined, { projectList: PROJECTS });

    // when
    await renderApp('/finance/contracts', { rootStore: fakes.rootStore });
    await userEvent.selectOptions(await screen.findByRole('combobox', { name: 'Projekt' }), 'Move');

    // then
    expect(fakes.andyContract.GET).toHaveBeenLastCalledWith('/contracts', {
      params: { query: { page: 0, size: 20, status: 'ACTIVE', project: 'move' } },
    });
  });

  it('that the filter of the shopping list should result into a reload for the project', async () => {
    // given
    const fakes = fakeRootStore(undefined, { projectList: PROJECTS });

    // when
    await renderApp('/shopping', { rootStore: fakes.rootStore });
    await userEvent.selectOptions(await screen.findByRole('combobox', { name: 'Projekt' }), 'Move');

    // then
    expect(fakes.andyShopping.GET).toHaveBeenCalledWith('/shopping-items', { params: { query: { project: 'move' } } });
  });

  it('that the filter of the invoices should result into a reload for the project', async () => {
    // given
    const fakes = fakeRootStore(undefined, { projectList: PROJECTS });

    // when
    await renderApp('/finance', { rootStore: fakes.rootStore });
    await userEvent.selectOptions(await screen.findByRole('combobox', { name: 'Projekt' }), 'Move');

    // then
    expect(fakes.andyInvoice.GET).toHaveBeenLastCalledWith('/invoices', {
      params: { query: { page: 0, size: 20, status: 'OPEN', project: 'move' } },
    });
  });

  it('that the alert and appointment lists should show the project mark and filter', async () => {
    // given
    const alertList = {
      totalPages: 1,
      totalCount: 1,
      items: [
        {
          id: 'a',
          area: 'PERSONAL',
          tags: [],
          title: 'Disk',
          severity: 'INFO',
          status: 'OPEN',
          projectId: 'move',
          createdDate: '2026-11-26T10:00:00Z',
        },
      ],
    } as never;
    const alerts = fakeRootStore(undefined, { alertList, projectList: PROJECTS });
    await renderApp('/alerts', { rootStore: alerts.rootStore });

    // when
    await userEvent.selectOptions(await screen.findByRole('combobox', { name: 'Projekt' }), 'Move');

    // then
    expect(await screen.findByText('Move', { selector: '.project-tag span' })).toBeInTheDocument();
    expect(alerts.andyAlert.GET).toHaveBeenLastCalledWith('/alerts', {
      params: { query: expect.objectContaining({ project: 'move' }) as unknown },
    });
  });

  it('that the appointment list and month should be limited to a project', async () => {
    // given
    const appointmentList = {
      totalPages: 1,
      totalCount: 1,
      items: [
        {
          id: 'd',
          area: 'PERSONAL',
          tags: [],
          title: 'Dentist',
          // The list shows upcoming appointments only, so the date must not be fixed.
          start: new Date(Date.now() + 2 * 24 * 60 * 60 * 1000).toISOString(),
          allDay: false,
          status: 'SCHEDULED',
          projectId: 'move',
          edited: false,
        },
      ],
    } as never;
    const fakes = fakeRootStore(undefined, { appointmentList, projectList: PROJECTS });
    await renderApp('/calendar', { rootStore: fakes.rootStore });
    await userEvent.selectOptions(await screen.findByRole('combobox', { name: 'Projekt' }), 'Move');
    expect(await screen.findByText('Move', { selector: '.project-tag span' })).toBeInTheDocument();

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Monat' }));
    await userEvent.selectOptions(screen.getByRole('combobox', { name: 'Projekt' }), 'Alle Projekte');
    await userEvent.selectOptions(screen.getByRole('combobox', { name: 'Projekt' }), 'Taxes');

    // then
    expect(fakes.andyAppointment.GET).toHaveBeenLastCalledWith('/appointments/range', {
      params: { query: expect.objectContaining({ project: 'taxes' }) as unknown },
    });
  });
});

describe('project choice of the details', () => {
  it('that choosing a project at a task should result into the save with this project', async () => {
    // given
    const fakes = fakeRootStore(undefined, { task: TASK, projectList: PROJECTS });
    await renderApp('/tasks/task-1', { rootStore: fakes.rootStore });
    const select = await screen.findByRole('combobox', { name: 'Projekt (optional)' });
    await screen.findByRole('option', { name: 'Move' });

    // when
    await userEvent.selectOptions(select, 'Move');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(optionNames(select)).toEqual(['Kein Projekt', 'Move']);
    expect(fakes.andyTask.PUT).toHaveBeenCalledWith('/tasks/{id}', {
      params: { path: { id: 'task-1' } },
      body: expect.objectContaining({ projectId: 'move', version: 3 }) as unknown,
    });
  });

  it('that a task of an archived project should result into its name as option and the origin, removable and discardable', async () => {
    // given
    const task = { ...TASK, data: { ...TASK.data, projectId: 'taxes' } };
    const fakes = fakeRootStore(undefined, { task, projectList: PROJECTS });
    await renderApp('/tasks/task-1', { rootStore: fakes.rootStore });
    const select = await screen.findByRole('combobox', { name: 'Projekt (optional)' });
    await screen.findByText('Projekt: Taxes');

    // when
    await userEvent.selectOptions(select, 'Kein Projekt');
    await userEvent.click(screen.getByRole('button', { name: 'Verwerfen' }));

    // then
    expect(select).toHaveValue('taxes');
    expect(optionNames(select)).toEqual(['Kein Projekt', 'Taxes', 'Move']);

    // when
    await userEvent.selectOptions(select, 'Kein Projekt');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(fakes.andyTask.PUT).toHaveBeenCalledWith('/tasks/{id}', {
      params: { path: { id: 'task-1' } },
      body: expect.not.objectContaining({ projectId: expect.anything() as unknown }) as unknown,
    });
  });

  it('that a project that is not loaded yet should result into its id as option', async () => {
    // given
    const task = { ...TASK, data: { ...TASK.data, projectId: 'unknown' } };
    const fakes = fakeRootStore(undefined, { task });

    // when
    await renderApp('/tasks/task-1', { rootStore: fakes.rootStore });

    // then
    expect(await screen.findByRole('option', { name: 'unknown' })).toBeInTheDocument();
  });

  it('that choosing a project at a note and an appointment should result into the save with this project', async () => {
    // given
    const notes = fakeRootStore(undefined, { note: NOTE, projectList: PROJECTS });
    const { unmount } = await renderApp('/notes/note-1', { rootStore: notes.rootStore });
    await screen.findByRole('option', { name: 'Move' });

    // when
    await userEvent.selectOptions(screen.getByRole('combobox', { name: 'Projekt (optional)' }), 'Move');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(notes.andyNote.PUT).toHaveBeenCalledWith('/notes/{id}', {
      params: { path: { id: 'note-1' } },
      body: expect.objectContaining({ projectId: 'move' }) as unknown,
    });
    unmount();

    // given
    const appointments = fakeRootStore(undefined, { appointment: APPOINTMENT, projectList: PROJECTS });
    await renderApp('/calendar/appointment-1', { rootStore: appointments.rootStore });
    await screen.findByRole('option', { name: 'Move' });

    // when
    await userEvent.selectOptions(screen.getByRole('combobox', { name: 'Projekt (optional)' }), 'Move');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(appointments.andyAppointment.PUT).toHaveBeenCalledWith('/appointments/{id}', {
      params: { path: { id: 'appointment-1' } },
      body: expect.objectContaining({ projectId: 'move' }) as unknown,
    });
  });

  it('that choosing a project at an alert should result into its own request and a failing one into a hint', async () => {
    // given
    const fakes = fakeRootStore(undefined, { alert: ALERT, projectList: PROJECTS });
    await renderApp('/alerts/alert-1', { rootStore: fakes.rootStore });
    const select = await screen.findByRole('combobox', { name: 'Projekt (optional)' });
    await screen.findByRole('option', { name: 'Move' });

    // when
    await userEvent.selectOptions(select, 'Move');

    // then
    expect(fakes.andyAlert.PUT).toHaveBeenCalledWith('/alerts/{id}/project', {
      params: { path: { id: 'alert-1' } },
      body: { projectId: 'move' },
    });

    // given
    fakes.andyAlert.PUT.mockRejectedValueOnce(new Error('offline'));

    // when
    await userEvent.selectOptions(select, 'Kein Projekt');

    // then
    expect(await screen.findByText(/Das Projekt konnte nicht gespeichert werden/)).toBeInTheDocument();
  });
});

describe('project choice of the quick input', () => {
  it('that choosing a project should result into the input with this project and a reset after sending', async () => {
    // given
    const fakes = fakeRootStore(undefined, { projectList: PROJECTS });
    await renderApp('/', { rootStore: fakes.rootStore });
    const select = await screen.findByRole('combobox', { name: 'Projekt (optional)' });
    await screen.findByRole('option', { name: 'Move' });

    // when
    await userEvent.selectOptions(select, 'Move');
    await userEvent.type(screen.getByLabelText('Eingabe'), 'Order boxes');
    await userEvent.click(screen.getByRole('button', { name: 'Absenden' }));

    // then
    expect(optionNames(select)).toEqual(['Kein Projekt', 'Move']);
    expect(fakes.andyCore.POST).toHaveBeenCalledWith('/inbound-events/manual', {
      body: { text: 'Order boxes', area: 'PERSONAL', projectId: 'move' },
    });
    expect(select).toHaveValue('');
  });

  it('that another area should result into the projects of this area and no chosen project', async () => {
    // given
    const fakes = fakeRootStore(undefined, { projectList: PROJECTS });
    await renderApp('/', { rootStore: fakes.rootStore });
    const select = await screen.findByRole('combobox', { name: 'Projekt (optional)' });
    await screen.findByRole('option', { name: 'Move' });
    await userEvent.selectOptions(select, 'Move');

    // when
    await userEvent.click(
      within(screen.getByRole('group', { name: 'Lebensbereich' })).getByRole('button', { name: 'Beruflich' }),
    );

    // then
    expect(select).toHaveValue('');
    expect(optionNames(select)).toEqual(['Kein Projekt', 'Relaunch']);
  });
});
