import { expect, test, type Page } from '@playwright/test';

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

async function recordNotifications(page: Page): Promise<void> {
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
}

async function allowNotifications(page: Page): Promise<void> {
  await page.getByRole('button', { name: 'Benutzermenü' }).click();
  const checkbox = page.getByRole('checkbox', { name: 'Benachrichtigungen (Warnungen, Termine, neue Aufgaben)' });
  await checkbox.check();
  await expect(checkbox).toBeChecked();
  await page.keyboard.press('Escape');
}

function shown(page: Page): Promise<string[]> {
  return page.evaluate(() => window.shownNotifications.map((notification) => JSON.stringify(notification)));
}

test('that a new alert should result into a notification of the operating system once the user allowed it', async ({
  page,
}, testInfo) => {
  // given
  const marker = `[e2e-alert-notify-${testInfo.project.name}-${String(Date.now())}]`;
  // The browser shows the permission dialog and the notification itself; a recording replacement stands in for them.
  await recordNotifications(page);
  await signIn(page);
  await page.getByRole('button', { name: 'Benutzermenü' }).click();
  const checkbox = page.getByRole('checkbox', { name: 'Benachrichtigungen (Warnungen, Termine, neue Aufgaben)' });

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

test('that a new task should result into a notification', async ({ page }, testInfo) => {
  // given
  const marker = `[e2e-task-notify-${testInfo.project.name}-${String(Date.now())}]`;
  await recordNotifications(page);
  await signIn(page);
  await allowNotifications(page);

  // when
  await submitInput(page, `Buy a present ${marker}`);

  // then
  await expect
    .poll(() => shown(page), { timeout: 30_000 })
    .toEqual(
      expect.arrayContaining([
        expect.stringMatching(new RegExp(`Neue Aufgabe: .*${marker.replace(/[[\]-]/g, '\\$&')}`)),
      ]),
    );
});

test('that an appointment that begins in a few minutes should result into a notification', async ({
  page,
}, testInfo) => {
  // given
  const marker = `[e2e-appointment-soon-${testInfo.project.name}-${String(Date.now())}]`;
  await recordNotifications(page);
  await signIn(page);
  await allowNotifications(page);

  // when
  await submitInput(page, `Dentist in a moment ${marker}`);

  // then
  await expect
    .poll(() => shown(page), { timeout: 60_000 })
    .toEqual(
      expect.arrayContaining([expect.stringMatching(new RegExp(`Min\\.: .*${marker.replace(/[[\]-]/g, '\\$&')}`))]),
    );
});
