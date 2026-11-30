import { afterEach, describe, expect, it, vi } from 'vitest';

import { browserNotifier } from './notifier';

class FakeNotification {
  static permission: NotificationPermission = 'default';
  static requestPermission = vi.fn(() => Promise.resolve<NotificationPermission>('granted'));
  static created: FakeNotification[] = [];

  onclick: (() => void) | null = null;
  close = vi.fn();

  constructor(
    readonly title: string,
    readonly options: NotificationOptions,
  ) {
    FakeNotification.created.push(this);
  }
}

describe('browserNotifier', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    FakeNotification.created = [];
    FakeNotification.permission = 'default';
  });

  it('that a browser without notifications should result into unsupported', async () => {
    // when / then
    expect('Notification' in window).toBe(false);
    expect(browserNotifier.permission()).toBe('unsupported');
    expect(await browserNotifier.request()).toBe('unsupported');
  });

  it('that a browser with notifications should result into its permission and the answer of the user', async () => {
    // given
    vi.stubGlobal('Notification', FakeNotification);
    FakeNotification.permission = 'denied';

    // when / then
    expect(browserNotifier.permission()).toBe('denied');
    expect(await browserNotifier.request()).toBe('granted');
  });

  it('that showing should result into a notification that opens the alert when it is clicked', () => {
    // given
    vi.stubGlobal('Notification', FakeNotification);
    const onClick = vi.fn();

    // when
    browserNotifier.show({ title: 'NAS disk almost full', body: 'nas01', tag: 'alert-1' }, onClick);
    const notification = FakeNotification.created[0];
    notification?.onclick?.();

    // then
    expect(notification?.title).toBe('NAS disk almost full');
    expect(notification?.options).toMatchObject({ body: 'nas01', tag: 'alert-1' });
    expect(notification?.close).toHaveBeenCalled();
    expect(onClick).toHaveBeenCalledOnce();
  });
});
