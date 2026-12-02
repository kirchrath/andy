import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';

import { readPreference, STORAGE_KEYS } from '../services';
import { ALERT, APPOINTMENT, CONTRACT, fakeRootStore, INVOICE, renderApp, TASK } from '../test';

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
    const checkbox = screen.getByRole('checkbox', { name: 'Benachrichtigungen (Warnungen, Termine, neue Aufgaben)' });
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
    expect(
      screen.getByRole('checkbox', { name: 'Benachrichtigungen (Warnungen, Termine, neue Aufgaben)' }),
    ).toBeDisabled();
    expect(screen.getByText('Dieser Browser kann keine Benachrichtigungen anzeigen.')).toBeInTheDocument();
  });

  it('that blocked notifications should result into a disabled switch with a hint', async () => {
    // when
    await openMenu({ notifierPermission: 'denied' });

    // then
    expect(
      screen.getByRole('checkbox', { name: 'Benachrichtigungen (Warnungen, Termine, neue Aufgaben)' }),
    ).toBeDisabled();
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

  it('that a new task should result into a notification whose click opens the task', async () => {
    // given
    window.localStorage.setItem(STORAGE_KEYS.alertNotifications, 'true');
    const fakes = fakeRootStore(undefined, {
      notifierPermission: 'granted',
      task: { ...TASK, audit: { ...TASK.audit, version: 0 } },
    });
    const { router } = await renderApp('/', { rootStore: fakes.rootStore });

    // when
    fakes.taskPush.handlers[0]?.onSignal({ id: 'task-9' });

    // then
    await waitFor(() => {
      expect(fakes.notifier.show).toHaveBeenCalledOnce();
    });
    const [content, onClick] = fakes.notifier.show.mock.calls[0] as [{ title: string }, () => void];
    expect(content.title).toBe('Neue Aufgabe: Pay the electricity bill');

    // when
    onClick();

    // then
    await waitFor(() => {
      expect(router.state.location.pathname).toBe('/tasks/task-9');
    });
  });

  it('that a new invoice should result into a notification whose click opens the invoice', async () => {
    // given
    window.localStorage.setItem(STORAGE_KEYS.alertNotifications, 'true');
    const fakes = fakeRootStore(undefined, {
      notifierPermission: 'granted',
      invoice: { ...INVOICE, audit: { ...INVOICE.audit, version: 0 } },
    });
    const { router } = await renderApp('/', { rootStore: fakes.rootStore });

    // when
    fakes.invoicePush.handlers[0]?.onSignal({ id: 'invoice-9' });

    // then
    await waitFor(() => {
      expect(fakes.notifier.show).toHaveBeenCalledOnce();
    });
    const [content, onClick] = fakes.notifier.show.mock.calls[0] as [{ title: string }, () => void];
    expect(content.title).toMatch(/^Neue Rechnung: Power Ltd · /);

    // when
    onClick();

    // then
    await waitFor(() => {
      expect(router.state.location.pathname).toBe('/finance/invoices/invoice-9');
    });
  });

  it('that a new contract should result into a notification whose click opens the contract', async () => {
    // given
    window.localStorage.setItem(STORAGE_KEYS.alertNotifications, 'true');
    const fakes = fakeRootStore(undefined, {
      notifierPermission: 'granted',
      contract: { ...CONTRACT, audit: { ...CONTRACT.audit, version: 0 } },
    });
    const { router } = await renderApp('/', { rootStore: fakes.rootStore });

    // when
    fakes.contractPush.handlers[0]?.onSignal({ id: 'contract-9' });

    // then
    await waitFor(() => {
      expect(fakes.notifier.show).toHaveBeenCalledOnce();
    });
    const [content, onClick] = fakes.notifier.show.mock.calls[0] as [{ title: string }, () => void];
    expect(content.title).toBe('Neuer Vertrag: Telekom · Mobile plan');

    // when
    onClick();

    // then
    await waitFor(() => {
      expect(router.state.location.pathname).toBe('/finance/contracts/contract-9');
    });
  });

  it('that an appointment that begins soon should result into a notification whose click opens the appointment', async () => {
    // given
    window.localStorage.setItem(STORAGE_KEYS.alertNotifications, 'true');
    const soon = new Date(Date.now() + 3 * 60_000).toISOString();
    const appointment = {
      id: 'appointment-9',
      area: 'PERSONAL' as const,
      tags: [],
      title: APPOINTMENT.data.title,
      start: soon,
      allDay: false,
      status: 'SCHEDULED' as const,
      edited: false,
    };
    const fakes = fakeRootStore(undefined, {
      notifierPermission: 'granted',
      appointmentList: { items: [appointment], totalPages: 1, totalCount: 1 },
    });
    const { router } = await renderApp('/', { rootStore: fakes.rootStore });

    // then
    await waitFor(() => {
      expect(fakes.notifier.show).toHaveBeenCalledOnce();
    });
    const [content, onClick] = fakes.notifier.show.mock.calls[0] as [{ title: string }, () => void];
    expect(content.title).toMatch(/^In [123] Min\.: Dentist Dr\. Weber$/);

    // when
    onClick();

    // then
    await waitFor(() => {
      expect(router.state.location.pathname).toBe('/calendar/appointment-9');
    });
  });
});
