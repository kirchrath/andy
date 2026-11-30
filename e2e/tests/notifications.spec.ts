import { expect, test } from '@playwright/test';

import { signIn } from './signIn.ts';
import { submitInput } from './submitInput.ts';

interface RecordedNotification {
  title: string;
  body?: string;
  tag?: string;
}

declare global {
  interface Window {
    shownNotifications: RecordedNotification[];
  }
}

test('that a new alert should result into a notification of the operating system once the user allowed it', async ({
  page,
}, testInfo) => {
  // given
  const marker = `[e2e-alert-notify-${testInfo.project.name}-${String(Date.now())}]`;
  // The browser shows the permission dialog and the notification itself; a recording replacement stands in for them.
  await page.addInitScript(() => {
    window.shownNotifications = [];
    class RecordingNotification {
      static permission: NotificationPermission = 'default';
      static requestPermission(): Promise<NotificationPermission> {
        RecordingNotification.permission = 'granted';
        return Promise.resolve('granted');
      }
      onclick: (() => void) | null = null;
      constructor(title: string, options?: NotificationOptions) {
        window.shownNotifications.push({
          title,
          ...(options?.body === undefined ? {} : { body: options.body }),
          tag: options?.tag ?? '',
        });
      }
      close(): void {
        // nothing to close
      }
    }
    Object.defineProperty(window, 'Notification', { value: RecordingNotification, configurable: true });
  });
  await signIn(page);
  await page.getByRole('button', { name: 'Benutzermenü' }).click();
  const checkbox = page.getByRole('checkbox', { name: 'Benachrichtigung bei neuen Warnungen' });

  // when
  await checkbox.check();

  // then
  await expect(checkbox).toBeChecked();

  // when
  await submitInput(page, `The NAS disk is almost full ${marker}`);

  // then
  await expect
    .poll(() => page.evaluate(() => window.shownNotifications.map((notification) => JSON.stringify(notification))), {
      timeout: 30_000,
    })
    .toEqual(expect.arrayContaining([expect.stringContaining(marker)]));
});
