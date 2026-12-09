import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';

import type { ProjectListDto } from '../api';
import { APPOINTMENT, fakeRootStore, NOTE, renderApp, TASK } from '../test';

/** Projects for the selections: two active ones, an archived one and a proposal. */
const PROJECTS: ProjectListDto = {
  totalPages: 1,
  totalCount: 4,
  items: [
    { id: 'move', name: 'Move', status: 'ACTIVE' },
    { id: 'taxes', name: 'Taxes', status: 'ARCHIVED' },
    { id: 'relaunch', name: 'Relaunch', status: 'ACTIVE' },
    { id: 'idea', name: 'Idea', status: 'PROPOSED' },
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

  it('that the filter of notes should result into reloads for the project', async () => {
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

  it('that the appointment list and month should be limited to a project', async () => {
    // given
    const appointmentList = {
      totalPages: 1,
      totalCount: 1,
      items: [
        {
          id: 'd',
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
    expect(optionNames(select)).toEqual(['Kein Projekt', 'Move', 'Relaunch']);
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
    expect(optionNames(select)).toEqual(['Kein Projekt', 'Taxes', 'Move', 'Relaunch']);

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
    expect(optionNames(select)).toEqual(['Kein Projekt', 'Move', 'Relaunch']);
    expect(fakes.andyInput.POST).toHaveBeenCalledWith('/inputs', {
      body: { text: 'Order boxes', projectId: 'move' },
    });
    expect(select).toHaveValue('');
  });
});
