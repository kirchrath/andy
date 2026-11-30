import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';

import { readPreference, STORAGE_KEYS } from '../services';
import { ALERT, fakeRootStore, renderApp } from '../test';

async function openMenu(options: Parameters<typeof fakeRootStore>[1] = {}) {
  const fakes = fakeRootStore(undefined, options);
  await renderApp('/', { rootStore: fakes.rootStore });
  await userEvent.click(screen.getByRole('button', { name: 'Benutzermenü' }));
  return fakes;
}

describe('NotificationSettings', () => {
  it('that switching the notifications on and off should result into a remembered choice', async () => {
    // given
    const { notifier } = await openMenu();
    const checkbox = screen.getByRole('checkbox', { name: 'Benachrichtigung bei neuen Warnungen' });
    expect(checkbox).not.toBeChecked();

    // when
    await userEvent.click(checkbox);

    // then
    await waitFor(() => {
      expect(checkbox).toBeChecked();
    });
    expect(notifier.request).toHaveBeenCalledOnce();
    expect(readPreference(STORAGE_KEYS.alertNotifications)).toBe('true');

    // when
    await userEvent.click(checkbox);

    // then
    expect(checkbox).not.toBeChecked();
    expect(readPreference(STORAGE_KEYS.alertNotifications)).toBe('false');
  });

  it('that a browser without notifications should result into a disabled switch with a hint', async () => {
    // when
    await openMenu({ notifierPermission: 'unsupported' });

    // then
    expect(screen.getByRole('checkbox', { name: 'Benachrichtigung bei neuen Warnungen' })).toBeDisabled();
    expect(screen.getByText('Dieser Browser kann keine Benachrichtigungen anzeigen.')).toBeInTheDocument();
  });

  it('that blocked notifications should result into a disabled switch with a hint', async () => {
    // when
    await openMenu({ notifierPermission: 'denied' });

    // then
    expect(screen.getByRole('checkbox', { name: 'Benachrichtigung bei neuen Warnungen' })).toBeDisabled();
    expect(screen.getByText(/Der Browser blockiert Benachrichtigungen für Andy/)).toBeInTheDocument();
  });

  it('that a new alert should result into a notification whose click opens the alert', async () => {
    // given
    window.localStorage.setItem(STORAGE_KEYS.alertNotifications, 'true');
    const fakes = fakeRootStore(undefined, { notifierPermission: 'granted' });
    fakes.andyAlert.GET.mockImplementation(() =>
      Promise.resolve({ data: ALERT, error: undefined, response: new Response() }),
    );
    const { router } = await renderApp('/', { rootStore: fakes.rootStore });

    // when
    fakes.alertPush.handlers[0]?.onSignal({ id: 'alert-9' });

    // then
    await waitFor(() => {
      expect(fakes.notifier.show).toHaveBeenCalledOnce();
    });
    const [, onClick] = fakes.notifier.show.mock.calls[0] as [unknown, () => void];

    // when
    onClick();

    // then
    await waitFor(() => {
      expect(router.state.location.pathname).toBe('/alerts/alert-9');
    });
  });
});
