import { describe, expect, it, vi } from 'vitest';

import type { TaskDto } from '../api';
import { readPreference, STORAGE_KEYS, writePreference } from '../services';
import { fakeAndyTaskClient, fakeNotifier, fakePushConnector, TASK } from '../test';
import { NotificationSettingsStore } from './NotificationSettingsStore';
import { TaskNotificationStore } from './TaskNotificationStore';

function taskWith(data: Partial<TaskDto['data']>, version = 0): TaskDto {
  return { data: { ...TASK.data, ...data }, audit: { ...TASK.audit, version } };
}

function createStore(task: TaskDto | null = TASK, active = true) {
  if (active) {
    writePreference(STORAGE_KEYS.notifications, 'true');
  }
  const andyTask = fakeAndyTaskClient(undefined, task);
  const push = fakePushConnector();
  const notifier = fakeNotifier('granted');
  const settings = new NotificationSettingsStore(notifier.notifier);
  const translate = (key: string, options?: Record<string, unknown>) => `${key}:${JSON.stringify(options ?? {})}`;
  const store = new TaskNotificationStore(andyTask.client, push.connect, notifier.notifier, settings, translate);
  return { store, andyTask, push, notifier, settings };
}

describe('TaskNotificationStore', () => {
  it('that a new open task should result into a notification that opens the task when it is clicked', async () => {
    // given
    const { store, push, andyTask, notifier } = createStore(
      taskWith({ title: 'Pay the bill', description: 'Customer 4711', dueDate: '2026-12-01T10:00:00Z' }),
    );
    const onOpen = vi.fn();
    store.start(onOpen);
    store.start(onOpen);

    // when
    push.handlers[0]?.onSignal({ id: 'task-1' });
    push.handlers[0]?.onConnected();
    push.handlers[0]?.onDisconnected();

    // then
    await vi.waitFor(() => {
      expect(notifier.show).toHaveBeenCalledOnce();
    });
    expect(push.connect).toHaveBeenCalledTimes(1);
    expect(andyTask.GET).toHaveBeenCalledWith('/tasks/{id}', { params: { path: { id: 'task-1' } } });
    const [content, onClick] = notifier.show.mock.calls[0] as [
      { title: string; body: string; tag: string },
      () => void,
    ];
    expect(content.title).toBe('notifications.taskTitle:{"title":"Pay the bill"}');
    expect(content.body).toMatch(/^notifications\.taskDue:\{"date":".+"\} · Customer 4711$/);
    expect(content.tag).toBe('task-1');
    onClick();
    expect(onOpen).toHaveBeenCalledWith('task-1');
  });

  it('that a signal for the whole list without a task should result into no notification', async () => {
    // given
    const { store, push, andyTask, notifier } = createStore();
    store.start(vi.fn());

    // when
    push.handlers[0]?.onSignal({});
    await Promise.resolve();

    // then
    expect(andyTask.GET).not.toHaveBeenCalled();
    expect(notifier.show).not.toHaveBeenCalled();
  });

  it('that a task without description and due date should result into an empty text and a long one into a cut text', async () => {
    // given
    const bare = Object.fromEntries(
      Object.entries(TASK.data).filter(([key]) => key !== 'description' && key !== 'dueDate'),
    ) as TaskDto['data'];
    const plain = createStore({ data: bare, audit: { ...TASK.audit, version: 0 } });
    const longer = createStore(taskWith({ description: 'x'.repeat(200) }));
    plain.store.start(vi.fn());
    longer.store.start(vi.fn());

    // when
    plain.push.handlers[0]?.onSignal({ id: 'task-1' });
    longer.push.handlers[0]?.onSignal({ id: 'task-1' });

    // then
    await vi.waitFor(() => {
      expect(plain.notifier.show).toHaveBeenCalledOnce();
      expect(longer.notifier.show).toHaveBeenCalledOnce();
    });
    expect((plain.notifier.show.mock.calls[0] as [{ body: string }])[0].body).toBe('');
    expect((longer.notifier.show.mock.calls[0] as [{ body: string }])[0].body).toMatch(/…$/);
  });

  it.each([
    ['a changed task', taskWith({}, 1)],
    ['a done task', taskWith({ status: 'DONE' })],
  ])('that %s should result into no notification', async (_name, task) => {
    // given
    const { store, push, andyTask, notifier } = createStore(task);
    store.start(vi.fn());

    // when
    push.handlers[0]?.onSignal({ id: 'task-1' });

    // then
    await vi.waitFor(() => {
      expect(andyTask.GET).toHaveBeenCalledOnce();
    });
    expect(notifier.show).not.toHaveBeenCalled();
  });

  it('that inactive notifications should result into no request and no notification', () => {
    // given
    const { store, push, andyTask, notifier } = createStore(TASK, false);
    store.start(vi.fn());

    // when
    push.handlers[0]?.onSignal({ id: 'task-1' });

    // then
    expect(readPreference(STORAGE_KEYS.notifications)).toBeNull();
    expect(push.connect).not.toHaveBeenCalled();
    expect(andyTask.GET).not.toHaveBeenCalled();
    expect(notifier.show).not.toHaveBeenCalled();
  });

  it('that switching the notifications on and off should result into connecting and closing', async () => {
    // given
    const { store, push, settings } = createStore(TASK, false);
    store.start(vi.fn());

    // when
    await settings.enable();

    // then
    expect(push.connect).toHaveBeenCalledOnce();

    // when
    settings.disable();

    // then
    await vi.waitFor(() => {
      expect(push.close).toHaveBeenCalledOnce();
    });
  });

  it('that an unknown task or an unreachable backend should result into no notification', async () => {
    // given
    const missing = createStore(null);
    missing.store.start(vi.fn());
    const failing = createStore();
    failing.andyTask.GET.mockRejectedValueOnce(new Error('network down'));
    failing.store.start(vi.fn());

    // when
    missing.push.handlers[0]?.onSignal({ id: 'task-1' });
    failing.push.handlers[0]?.onSignal({ id: 'task-1' });

    // then
    await vi.waitFor(() => {
      expect(missing.andyTask.GET).toHaveBeenCalledOnce();
      expect(failing.andyTask.GET).toHaveBeenCalledOnce();
    });
    expect(missing.notifier.show).not.toHaveBeenCalled();
    expect(failing.notifier.show).not.toHaveBeenCalled();
  });

  it('that stopping should close the connection and starting again should connect again', async () => {
    // given
    const { store, push } = createStore();
    store.start(vi.fn());

    // when
    await store.stop();
    await store.stop();
    store.start(vi.fn());

    // then
    expect(push.close).toHaveBeenCalledOnce();
    expect(push.connect).toHaveBeenCalledTimes(2);
  });
});
