import { describe, expect, it, vi } from 'vitest';

import type { AlertDto } from '../api';
import { STORAGE_KEYS, writePreference } from '../services';
import { ALERT, fakeAndyAlertClient, fakeNotifier, fakePushConnector } from '../test';
import { AlertNotificationStore } from './AlertNotificationStore';
import { LifeAreaStore } from './LifeAreaStore';
import { NotificationSettingsStore } from './NotificationSettingsStore';

function alertWith(data: Partial<AlertDto['data']>, version = 0): AlertDto {
  return { data: { ...ALERT.data, ...data }, audit: { ...ALERT.audit, version } };
}

function createStore(alert: AlertDto | null = ALERT, permission: Parameters<typeof fakeNotifier>[0] = 'granted') {
  const andyAlert = fakeAndyAlertClient(undefined, alert);
  const push = fakePushConnector();
  const lifeAreaStore = new LifeAreaStore();
  const notifier = fakeNotifier(permission);
  const settings = new NotificationSettingsStore(notifier.notifier);
  const store = new AlertNotificationStore(andyAlert.client, push.connect, lifeAreaStore, notifier.notifier, settings);
  return { store, andyAlert, push, lifeAreaStore, notifier, settings };
}

describe('AlertNotificationStore', () => {
  it('that a new open alert should result into a notification that opens the alert when it is clicked', async () => {
    // given
    writePreference(STORAGE_KEYS.alertNotifications, 'true');
    const { store, push, andyAlert, notifier } = createStore();
    const onOpen = vi.fn();
    store.start(onOpen);
    store.start(onOpen);

    // when
    push.handlers[0]?.onSignal({ id: 'alert-1' });
    push.handlers[0]?.onConnected();
    push.handlers[0]?.onDisconnected();

    // then
    await vi.waitFor(() => {
      expect(notifier.show).toHaveBeenCalledOnce();
    });
    expect(push.connect).toHaveBeenCalledTimes(1);
    expect(andyAlert.GET).toHaveBeenCalledWith('/alerts/{id}', { params: { path: { id: 'alert-1' } } });
    const [content, onClick] = notifier.show.mock.calls[0] as [
      { title: string; body: string; tag: string },
      () => void,
    ];
    expect(content).toEqual({ title: 'NAS disk almost full', body: 'nas01 · Volume 1 is 94 % full', tag: 'alert-1' });
    onClick();
    expect(onOpen).toHaveBeenCalledWith('alert-1');
  });

  it('that a long text and a missing system should result into a cut text without system', async () => {
    // given
    writePreference(STORAGE_KEYS.alertNotifications, 'true');
    const { store, push, notifier } = createStore(alertWith({ message: 'x'.repeat(200) }, 0));
    const withoutSystem = alertWith({ message: 'Short' });
    delete (withoutSystem.data as { affectedSystem?: string }).affectedSystem;
    store.start(vi.fn());

    // when
    push.handlers[0]?.onSignal({ id: 'alert-1' });

    // then
    await vi.waitFor(() => {
      expect(notifier.show).toHaveBeenCalledOnce();
    });
    expect((notifier.show.mock.calls[0] as [{ body: string }])[0].body).toBe(`nas01 · ${'x'.repeat(112)}…`);

    // given
    const other = createStore(withoutSystem);
    writePreference(STORAGE_KEYS.alertNotifications, 'true');
    other.store.start(vi.fn());

    // when
    other.push.handlers[0]?.onSignal({ id: 'alert-2' });

    // then
    await vi.waitFor(() => {
      expect(other.notifier.show).toHaveBeenCalledOnce();
    });
    expect((other.notifier.show.mock.calls[0] as [{ body: string }])[0].body).toBe('Short');
  });

  it.each([
    ['a changed alert', alertWith({}, 1)],
    ['an acknowledged alert', alertWith({ status: 'ACKNOWLEDGED' })],
    ['an alert of a hidden area', alertWith({ area: 'WORK' })],
  ])('that %s should result into no notification', async (_name, alert) => {
    // given
    writePreference(STORAGE_KEYS.alertNotifications, 'true');
    const { store, push, andyAlert, notifier, lifeAreaStore } = createStore(alert);
    lifeAreaStore.changeVisibility('WORK', false);
    store.start(vi.fn());

    // when
    push.handlers[0]?.onSignal({ id: 'alert-1' });

    // then
    await vi.waitFor(() => {
      expect(andyAlert.GET).toHaveBeenCalledOnce();
    });
    expect(notifier.show).not.toHaveBeenCalled();
  });

  it('that inactive notifications should result into no request and no notification', async () => {
    // given
    const { store, push, andyAlert, notifier } = createStore();
    store.start(vi.fn());

    // when
    push.handlers[0]?.onSignal({ id: 'alert-1' });

    // then
    await Promise.resolve();
    expect(andyAlert.GET).not.toHaveBeenCalled();
    expect(notifier.show).not.toHaveBeenCalled();
  });

  it('that an unknown alert or an unreachable backend should result into no notification', async () => {
    // given
    writePreference(STORAGE_KEYS.alertNotifications, 'true');
    const missing = createStore(null);
    missing.store.start(vi.fn());
    const failing = createStore();
    failing.andyAlert.GET.mockRejectedValueOnce(new Error('network down'));
    failing.store.start(vi.fn());

    // when
    missing.push.handlers[0]?.onSignal({ id: 'alert-1' });
    failing.push.handlers[0]?.onSignal({ id: 'alert-1' });

    // then
    await vi.waitFor(() => {
      expect(missing.andyAlert.GET).toHaveBeenCalledOnce();
      expect(failing.andyAlert.GET).toHaveBeenCalledOnce();
    });
    expect(missing.notifier.show).not.toHaveBeenCalled();
    expect(failing.notifier.show).not.toHaveBeenCalled();
  });

  it('that stopping should result into a closed connection', async () => {
    // given
    const { store, push } = createStore();
    store.start(vi.fn());

    // when
    await store.stop();
    await store.stop();

    // then
    expect(push.close).toHaveBeenCalledTimes(1);
  });
});
