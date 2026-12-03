import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';

import type { AlertDto, TaskListDto } from '../api';
import { ALERT, fakeRootStore, renderApp, TASK } from '../test';

const TAGGED_TASKS: TaskListDto = {
  items: [
    {
      area: 'PERSONAL',
      tags: ['home', 'urgent'],
      id: 'task-1',
      title: 'Pay the electricity bill',
      priority: 'NORMAL',
      status: 'OPEN',
      edited: false,
    },
  ],
  totalPages: 1,
  totalCount: 1,
};

function optionNames(select: HTMLElement): string[] {
  return within(select)
    .getAllByRole('option')
    .map((option) => option.textContent);
}

describe('tags in the lists', () => {
  it('that tagged tasks should result into tag marks and a filter with the known tags', async () => {
    // given
    const fakes = fakeRootStore(undefined, { taskList: TAGGED_TASKS, taskTags: ['home', 'urgent'] });

    // when
    await renderApp('/tasks', { rootStore: fakes.rootStore });
    const filter = await screen.findByRole('combobox', { name: 'Tag' });
    await waitFor(() => {
      expect(optionNames(filter)).toEqual(['Alle Tags', 'home', 'urgent']);
    });

    // then
    expect(screen.getByLabelText('Tags')).toHaveTextContent('homeurgent');
    expect(fakes.rootStore.tagSuggestionStore.tagsOf('tasks')).toEqual(['home', 'urgent']);
  });

  it('that choosing a tag in each list should result into a reload for the tag', async () => {
    // given
    const fakes = fakeRootStore(undefined, {
      taskTags: ['urgent'],
      noteTags: ['urgent'],
      alertTags: ['urgent'],
      appointmentTags: ['urgent'],
      invoiceTags: ['urgent'],
      contractTags: ['urgent'],
    });
    const lists = [
      { page: '/tasks', path: '/tasks', get: fakes.andyTask.GET },
      { page: '/notes', path: '/notes', get: fakes.andyNote.GET },
      { page: '/alerts', path: '/alerts', get: fakes.andyAlert.GET },
      { page: '/calendar', path: '/appointments', get: fakes.andyAppointment.GET },
      { page: '/finance', path: '/invoices', get: fakes.andyInvoice.GET },
      { page: '/finance/contracts', path: '/contracts', get: fakes.andyContract.GET },
    ];

    for (const { page, path, get } of lists) {
      // when
      const { unmount } = await renderApp(page, { rootStore: fakes.rootStore });
      const filter = await screen.findByRole('combobox', { name: 'Tag' });
      await waitFor(() => {
        expect(optionNames(filter)).toEqual(['Alle Tags', 'urgent']);
      });
      await userEvent.selectOptions(filter, 'urgent');

      // then
      expect(get).toHaveBeenLastCalledWith(path, {
        params: { query: expect.objectContaining({ tag: 'urgent' }) as unknown },
      });
      await userEvent.selectOptions(screen.getByRole('combobox', { name: 'Tag' }), 'Alle Tags');
      unmount();
    }
  });

  it('that a tag that is no longer known should stay selectable in the filter', async () => {
    // given
    const fakes = fakeRootStore(undefined, { taskTags: ['urgent'] });
    await fakes.rootStore.taskListStore.changeTag('gone');

    // when
    await renderApp('/tasks', { rootStore: fakes.rootStore });
    const filter = await screen.findByRole('combobox', { name: 'Tag' });
    await waitFor(() => {
      expect(optionNames(filter)).toEqual(['Alle Tags', 'gone', 'urgent']);
    });

    // then
    expect(filter).toHaveValue('gone');
  });

  it('that a chosen tag in the appointments should result into no due tasks in the list', async () => {
    // given
    const fakes = fakeRootStore(undefined, {
      appointmentTags: ['urgent'],
      dueTaskList: {
        items: [
          {
            area: 'PERSONAL',
            tags: [],
            id: 'task-1',
            title: 'Pay the electricity bill',
            dueDate: new Date().toISOString(),
            priority: 'NORMAL',
            status: 'OPEN',
            edited: false,
          },
        ],
        totalPages: 1,
        totalCount: 1,
      },
    });
    await renderApp('/calendar', { rootStore: fakes.rootStore });
    expect(await screen.findByText('Pay the electricity bill')).toBeInTheDocument();

    // when
    await fakes.rootStore.appointmentListStore.changeTag('urgent');

    // then
    await waitFor(() => {
      expect(screen.queryByText('Pay the electricity bill')).toBeNull();
    });
  });
});

describe('editing the tags of an element', () => {
  it('that adding and removing tags in a task should result into the saved tags', async () => {
    // given
    const fakes = fakeRootStore(undefined, {
      task: { ...TASK, data: { ...TASK.data, tags: ['home'] } },
      taskTags: ['home', 'urgent', 'work'],
    });
    await renderApp('/tasks/task-1', { rootStore: fakes.rootStore });
    const input = await screen.findByLabelText('Tags');

    // when
    await userEvent.type(input, '  #Urgent  {Enter}');
    await userEvent.type(input, 'two words,');
    await userEvent.type(input, 'home{Enter}');
    await userEvent.type(input, 'blurred');
    await userEvent.tab();
    await userEvent.click(screen.getByRole('button', { name: 'Tag home entfernen' }));
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(fakes.andyTask.PUT).toHaveBeenCalledWith('/tasks/{id}', {
      params: { path: { id: 'task-1' } },
      body: expect.objectContaining({ tags: ['urgent', 'two words', 'blurred'] }) as unknown,
    });
  });

  it('that suggestions should not offer tags the element already has', async () => {
    // given
    const fakes = fakeRootStore(undefined, {
      noteTags: ['idea', 'plan'],
    });

    // when
    await renderApp('/notes/note-1', { rootStore: fakes.rootStore });
    const input = await screen.findByLabelText('Tags');
    await userEvent.type(input, 'idea{Enter}');

    // then
    await waitFor(() => {
      const suggestions = document.querySelectorAll('datalist option');
      expect([...suggestions].map((option) => option.getAttribute('value'))).toEqual(['plan']);
    });
  });

  it('that discarding changes should result into the stored tags', async () => {
    // given
    const fakes = fakeRootStore(undefined, {});
    await renderApp('/calendar/appointment-1', { rootStore: fakes.rootStore });
    const input = await screen.findByLabelText('Tags');
    await userEvent.type(input, 'doctor{Enter}');
    expect(screen.getByRole('button', { name: 'Tag doctor entfernen' })).toBeInTheDocument();

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Verwerfen' }));

    // then
    expect(screen.queryByRole('button', { name: 'Tag doctor entfernen' })).toBeNull();
  });

  it('that no more than the maximum of tags should result into a disabled input', async () => {
    // given
    const tags = Array.from({ length: 20 }, (_, index) => `tag${String(index)}`);
    const fakes = fakeRootStore(undefined, { task: { ...TASK, data: { ...TASK.data, tags } } });

    // when
    await renderApp('/tasks/task-1', { rootStore: fakes.rootStore });

    // then
    expect(await screen.findByLabelText('Tags')).toBeDisabled();
  });

  it('that tags of an alert should be saved at once and a failure should result into an error', async () => {
    // given
    const alert: AlertDto = { ...ALERT, data: { ...ALERT.data, tags: ['db'] } };
    const fakes = fakeRootStore(undefined, { alert });
    fakes.andyAlert.PUT.mockResolvedValueOnce({
      data: { ...alert, data: { ...alert.data, tags: ['db', 'night'] } },
      error: undefined,
      response: new Response(),
    });
    await renderApp('/alerts/alert-1', { rootStore: fakes.rootStore });
    const input = await screen.findByLabelText('Tags');

    // when
    await userEvent.type(input, 'night{Enter}');

    // then
    expect(fakes.andyAlert.PUT).toHaveBeenCalledWith('/alerts/{id}/tags', {
      params: { path: { id: 'alert-1' } },
      body: { tags: ['db', 'night'] },
    });
    expect(await screen.findByRole('button', { name: 'Tag night entfernen' })).toBeInTheDocument();

    // when
    fakes.andyAlert.PUT.mockResolvedValueOnce({
      data: undefined,
      error: undefined,
      response: new Response(null, { status: 500 }),
    });
    await userEvent.click(screen.getByRole('button', { name: 'Tag db entfernen' }));

    // then
    expect(await screen.findByText(/Die Tags konnten nicht gespeichert werden/)).toBeInTheDocument();
  });
});
