import { describe, expect, it } from 'vitest';

import { readPreference, STORAGE_KEYS, writePreference } from '../services';
import { fakeNotifier } from '../test';
import { NotificationSettingsStore } from './NotificationSettingsStore';

function createStore(permission: Parameters<typeof fakeNotifier>[0] = 'granted', answer?: 'granted' | 'denied') {
  const notifier = fakeNotifier(permission, answer);
  return { store: new NotificationSettingsStore(notifier.notifier), notifier };
}

describe('NotificationSettingsStore', () => {
  it('that switching on with a granted permission should result into active notifications that are remembered', async () => {
    // given
    const { store, notifier } = createStore('default');

    // when
    await store.enable();

    // then
    expect(notifier.request).toHaveBeenCalledOnce();
    expect(store.active).toBe(true);
    expect(store.supported).toBe(true);
    expect(store.blocked).toBe(false);
    expect(readPreference(STORAGE_KEYS.alertNotifications)).toBe('true');
  });

  it('that switching off should result into inactive notifications that are remembered', async () => {
    // given
    const { store } = createStore('default');
    await store.enable();

    // when
    store.disable();

    // then
    expect(store.active).toBe(false);
    expect(readPreference(STORAGE_KEYS.alertNotifications)).toBe('false');
  });

  it('that a refused permission should result into inactive and blocked notifications', async () => {
    // given
    const { store } = createStore('default', 'denied');

    // when
    await store.enable();

    // then
    expect(store.active).toBe(false);
    expect(store.blocked).toBe(true);
    expect(readPreference(STORAGE_KEYS.alertNotifications)).toBe('false');
  });

  it('that a browser without notifications should result into unsupported and inactive notifications', () => {
    // given
    writePreference(STORAGE_KEYS.alertNotifications, 'true');

    // when
    const { store } = createStore('unsupported');

    // then
    expect(store.supported).toBe(false);
    expect(store.active).toBe(false);
  });

  it('that a remembered choice with a granted permission should result into active notifications at the start', () => {
    // given
    writePreference(STORAGE_KEYS.alertNotifications, 'true');

    // when
    const { store } = createStore();

    // then
    expect(store.active).toBe(true);
  });
});
