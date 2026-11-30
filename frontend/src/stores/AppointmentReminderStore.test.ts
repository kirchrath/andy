import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import type { AppointmentListItemDto } from '../api';
import { STORAGE_KEYS, writePreference } from '../services';
import { fakeAndyAppointmentClient, fakeNotifier, fakePushConnector } from '../test';
import { AppointmentReminderStore, CHECK_SECONDS, REFRESH_MINUTES, REMINDER_MINUTES } from './AppointmentReminderStore';
import { LifeAreaStore } from './LifeAreaStore';
import { NotificationSettingsStore } from './NotificationSettingsStore';

const NOW = new Date('2026-12-01T09:00:00Z');
const MINUTE = 60_000;

function item(id: string, minutesToStart: number, data: Partial<AppointmentListItemDto> = {}): AppointmentListItemDto {
  return {
    id,
    area: 'PERSONAL',
    tags: [],
    title: `Appointment ${id}`,
    start: new Date(NOW.getTime() + minutesToStart * MINUTE).toISOString(),
    allDay: false,
    status: 'SCHEDULED',
    edited: false,
    ...data,
  };
}

function createStore(items: AppointmentListItemDto[], active = true) {
  if (active) {
    writePreference(STORAGE_KEYS.alertNotifications, 'true');
  }
  const andyAppointment = fakeAndyAppointmentClient({ items, totalPages: 1, totalCount: items.length });
  const push = fakePushConnector();
  const lifeAreaStore = new LifeAreaStore();
  const notifier = fakeNotifier('granted');
  const settings = new NotificationSettingsStore(notifier.notifier);
  const translate = (key: string, options?: Record<string, unknown>) => `${key}:${JSON.stringify(options ?? {})}`;
  const clock = { now: new Date(NOW) };
  const store = new AppointmentReminderStore(
    andyAppointment.client,
    push.connect,
    lifeAreaStore,
    notifier.notifier,
    settings,
    translate,
    () => clock.now,
  );
  return { store, andyAppointment, push, lifeAreaStore, notifier, clock, settings };
}

describe('AppointmentReminderStore', () => {
  beforeEach(() => {
    vi.useFakeTimers();
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it('that an appointment within the reminder time should result into one notification that opens it', async () => {
    // given
    const { store, notifier, andyAppointment } = createStore([
      { ...item('soon', 4), location: 'Practice' },
      item('later', 30),
    ]);
    const onOpen = vi.fn();

    // when
    store.start(onOpen);
    await vi.advanceTimersByTimeAsync(0);
    await vi.advanceTimersByTimeAsync(CHECK_SECONDS * 1000);

    // then
    expect(andyAppointment.GET).toHaveBeenCalledWith('/appointments/range', {
      params: {
        query: { from: NOW.toISOString(), to: new Date(NOW.getTime() + 24 * 60 * MINUTE).toISOString() },
      },
    });
    expect(notifier.show).toHaveBeenCalledOnce();
    const [content, onClick] = notifier.show.mock.calls[0] as [
      { title: string; body: string; tag: string },
      () => void,
    ];
    expect(content.title).toBe('notifications.appointmentTitle:{"title":"Appointment soon","minutes":4}');
    expect(content.body).toMatch(/ · Practice$/);
    expect(content.tag).toBe('soon');
    onClick();
    expect(onOpen).toHaveBeenCalledWith('soon');
  });

  it('that an appointment that comes near later should be announced once its time comes and only once', async () => {
    // given
    const { store, notifier, clock } = createStore([item('later', REMINDER_MINUTES + 3)]);
    store.start(vi.fn());
    await vi.advanceTimersByTimeAsync(0);
    expect(notifier.show).not.toHaveBeenCalled();

    // when
    clock.now = new Date(NOW.getTime() + 4 * MINUTE);
    await vi.advanceTimersByTimeAsync(CHECK_SECONDS * 1000);
    clock.now = new Date(NOW.getTime() + 5 * MINUTE);
    await vi.advanceTimersByTimeAsync(CHECK_SECONDS * 1000);

    // then
    expect(notifier.show).toHaveBeenCalledOnce();
    expect((notifier.show.mock.calls[0] as [{ title: string }])[0].title).toContain('"minutes":4');
  });

  it('that an appointment without location should result into the time only', async () => {
    // given
    const { store, notifier } = createStore([item('soon', 3)]);

    // when
    store.start(vi.fn());
    await vi.advanceTimersByTimeAsync(0);

    // then
    expect((notifier.show.mock.calls[0] as [{ body: string }])[0].body).not.toContain('·');
  });

  it.each([
    ['an all-day appointment', item('a', 3, { allDay: true })],
    ['a cancelled appointment', item('b', 3, { status: 'CANCELLED' })],
    ['an appointment that began', item('c', -1)],
    ['an appointment that is too far away', item('d', REMINDER_MINUTES + 1)],
    ['an appointment of a hidden area', item('e', 3, { area: 'WORK' })],
  ])('that %s should result into no notification', async (_name, appointment) => {
    // given
    const { store, notifier, lifeAreaStore } = createStore([appointment]);
    lifeAreaStore.changeVisibility('WORK', false);

    // when
    store.start(vi.fn());
    await vi.advanceTimersByTimeAsync(CHECK_SECONDS * 1000);

    // then
    expect(notifier.show).not.toHaveBeenCalled();
  });

  it('that inactive notifications should result into no notification', async () => {
    // given
    const { store, notifier } = createStore([item('soon', 3)], false);

    // when
    store.start(vi.fn());
    await vi.advanceTimersByTimeAsync(CHECK_SECONDS * 1000);

    // then
    expect(notifier.show).not.toHaveBeenCalled();
  });

  it('that switching the notifications on and off should result into watching and stopping', async () => {
    // given
    const { store, notifier, andyAppointment, push, settings } = createStore([item('soon', 3)], false);
    store.start(vi.fn());
    await vi.advanceTimersByTimeAsync(CHECK_SECONDS * 1000);
    expect(andyAppointment.GET).not.toHaveBeenCalled();
    expect(push.connect).not.toHaveBeenCalled();

    // when
    await settings.enable();
    await vi.advanceTimersByTimeAsync(0);

    // then
    expect(notifier.show).toHaveBeenCalledOnce();

    // when
    settings.disable();
    await vi.advanceTimersByTimeAsync(0);

    // then
    expect(push.close).toHaveBeenCalledOnce();
  });

  it('that a push signal or the refresh time should result into loading the appointments again', async () => {
    // given
    const { store, push, andyAppointment } = createStore([]);
    store.start(vi.fn());
    store.start(vi.fn());
    await vi.advanceTimersByTimeAsync(0);
    andyAppointment.GET.mockClear();

    // when
    push.handlers[0]?.onSignal({ id: 'a' });
    push.handlers[0]?.onConnected();
    push.handlers[0]?.onDisconnected();
    await vi.advanceTimersByTimeAsync(REFRESH_MINUTES * MINUTE);

    // then
    expect(push.connect).toHaveBeenCalledTimes(1);
    expect(andyAppointment.GET.mock.calls.length).toBeGreaterThanOrEqual(3);
  });

  it('that a failing or unreachable backend should result into the known appointments being kept', async () => {
    // given
    const { store, andyAppointment, notifier, clock } = createStore([item('soon', 8)]);
    store.start(vi.fn());
    await vi.advanceTimersByTimeAsync(0);
    andyAppointment.GET.mockRejectedValueOnce(new Error('offline'));
    andyAppointment.GET.mockResolvedValueOnce({
      data: undefined,
      error: undefined,
      response: new Response(null, { status: 500 }),
    });

    // when
    await store.refresh();
    await store.refresh();
    clock.now = new Date(NOW.getTime() + 5 * MINUTE);
    store.check();

    // then
    expect(notifier.show).toHaveBeenCalledOnce();
  });

  it('that stopping should stop the timers and close the connection', async () => {
    // given
    const { store, push, andyAppointment, notifier } = createStore([item('soon', 3)]);
    store.start(vi.fn());
    await vi.advanceTimersByTimeAsync(0);
    andyAppointment.GET.mockClear();
    notifier.show.mockClear();

    // when
    await store.stop();
    await store.stop();
    await vi.advanceTimersByTimeAsync(REFRESH_MINUTES * MINUTE * 2);

    // then
    expect(push.close).toHaveBeenCalledOnce();
    expect(andyAppointment.GET).not.toHaveBeenCalled();
    expect(notifier.show).not.toHaveBeenCalled();
  });

  it('that stopping before starting should do nothing and the default clock should be the real one', async () => {
    // given
    const andyAppointment = fakeAndyAppointmentClient();
    const notifier = fakeNotifier('granted');
    const store = new AppointmentReminderStore(
      andyAppointment.client,
      fakePushConnector().connect,
      new LifeAreaStore(),
      notifier.notifier,
      new NotificationSettingsStore(notifier.notifier),
      () => '',
    );

    // when
    await store.stop();
    await store.refresh();

    // then
    expect(andyAppointment.GET).toHaveBeenCalledOnce();
  });
});
