import { act, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';

import { fakeRootStore, NOTIFICATION, renderApp } from '../test';

describe('NotificationsPage', () => {
  it('that no messages should result into a bell without number and an empty page', async () => {
    // when
    await renderApp('/notifications');

    // then
    expect(await screen.findByText('Keine Meldungen.')).toBeInTheDocument();
    const bell = screen.getByRole('link', { name: 'Meldungen (0)' });
    expect(within(bell).queryByText('0')).toBeNull();
  });

  it('that messages should result into a counted bell and entries that lead to the fix', async () => {
    // given
    const fakes = fakeRootStore(undefined, {
      notificationList: {
        items: [NOTIFICATION, { ...NOTIFICATION, id: 'notification-2', kind: 'TARGET_RECONNECT', text: 'Calendar' }],
      },
    });

    // when
    const { router } = await renderApp('/notifications', { rootStore: fakes.rootStore });

    // then
    expect(await screen.findByText('Die Quelle „Private mail“ muss neu verbunden werden.')).toBeInTheDocument();
    expect(screen.getByText('Das Ziel „Calendar“ muss neu verbunden werden.')).toBeInTheDocument();
    expect(within(screen.getByRole('link', { name: 'Meldungen (2)' })).getByText('2')).toBeInTheDocument();

    // when
    await userEvent.click(screen.getAllByRole('link', { name: 'Beheben' })[0] as HTMLElement);

    // then
    expect(router.state.location.pathname).toBe('/settings/sources');

    // when
    await act(() => router.navigate('/notifications'));
    await userEvent.click((await screen.findAllByRole('link', { name: 'Beheben' }))[1] as HTMLElement);

    // then
    expect(router.state.location.pathname).toBe('/settings/targets');
  });

  it('that a signal should result into a reloaded list and the bell on every page should open the messages', async () => {
    // given
    const fakes = fakeRootStore();
    const { router } = await renderApp('/tasks', { rootStore: fakes.rootStore });
    await screen.findByRole('link', { name: 'Meldungen (0)' });
    fakes.andyNotification.GET.mockResolvedValueOnce({
      data: { items: [NOTIFICATION] },
      error: undefined,
      response: new Response(),
    });

    // when
    act(() => {
      fakes.notificationPush.handlers[0]?.onSignal({});
    });

    // then
    await userEvent.click(await screen.findByRole('link', { name: 'Meldungen (1)' }));
    expect(router.state.location.pathname).toBe('/notifications');
  });

  it('that a failing load should result into an error with retry', async () => {
    // given
    const fakes = fakeRootStore(undefined, { notificationList: { items: [NOTIFICATION] } });
    fakes.andyNotification.GET.mockResolvedValueOnce({
      data: undefined,
      error: undefined,
      response: new Response(null, { status: 500 }),
    });
    await renderApp('/notifications', { rootStore: fakes.rootStore });

    // when
    await userEvent.click(await screen.findByRole('button', { name: 'Erneut versuchen' }));

    // then
    expect(await screen.findByText(/Private mail/)).toBeInTheDocument();
  });
});
