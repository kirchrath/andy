import { act, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import type { InvoiceListDto, InvoiceListItemDto } from '../api';
import { fakeRootStore, renderApp } from '../test';

const NOW = new Date(2026, 10, 26, 14, 30);

const LIST: InvoiceListDto = {
  totalPages: 2,
  totalCount: 21,
  items: [
    {
      area: 'PERSONAL',
      tags: [],
      id: 'overdue',
      issuer: 'Power Ltd',
      invoiceNumber: 'R-1',
      amount: 42.5,
      currency: 'EUR',
      dueDate: new Date(2026, 10, 24).toISOString(),
      status: 'OPEN',
      edited: false,
    },
    {
      area: 'PERSONAL',
      tags: [],
      id: 'timed',
      issuer: 'Gas Ltd',
      amount: 10,
      currency: 'EUR',
      dueDate: new Date(2026, 11, 1, 10).toISOString(),
      status: 'OPEN',
      edited: true,
    },
    {
      area: 'PERSONAL',
      tags: [],
      id: 'someday',
      issuer: 'Water Ltd',
      amount: 5,
      currency: 'EUR',
      status: 'OPEN',
      edited: false,
    },
  ],
};

async function renderPage(invoiceList: InvoiceListDto = LIST) {
  const fakes = fakeRootStore(undefined, { invoiceList });
  const rendered = await renderApp('/finance', { rootStore: fakes.rootStore });
  await screen.findByText('Power Ltd');
  return { ...fakes, ...rendered };
}

function entry(issuer: string): HTMLElement {
  const item = screen.getByText(issuer).closest('li');
  if (item === null) {
    throw new Error(`no entry for ${issuer}`);
  }
  return item;
}

function item(id: string, status: 'OPEN' | 'PAID' | 'CANCELLED', issuer: string): InvoiceListItemDto {
  return { area: 'PERSONAL', tags: [], id, issuer, amount: 1, currency: 'EUR', status, edited: false };
}

describe('InvoiceList', () => {
  beforeEach(() => {
    vi.useFakeTimers({ toFake: ['Date'], now: NOW });
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it('that opening the finance page should result into the open invoices with amounts and due dates', async () => {
    // when
    const { andyInvoice } = await renderPage();

    // then
    expect(screen.getByRole('heading', { level: 1, name: 'Finanzen & Verträge' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Rechnungen' })).toHaveAttribute('href', '/finance');
    expect(screen.getByRole('button', { name: 'Offen' })).toHaveAttribute('aria-pressed', 'true');
    expect(screen.getByText('21 offen')).toBeInTheDocument();
    expect(andyInvoice.GET).toHaveBeenCalledWith('/invoices', {
      params: { query: { page: 0, size: 20, status: 'OPEN' } },
    });
    expect(within(entry('Power Ltd')).getByText('überfällig · 24.11.').closest('.invoice-due')).toHaveClass(
      'is-overdue',
    );
    expect(within(entry('Power Ltd')).getByText('R-1 ·')).toBeInTheDocument();
    expect(within(entry('Power Ltd')).getByText(/42[.,]50/)).toBeInTheDocument();
    expect(within(entry('Gas Ltd')).getByText('fällig 01.12., 10:00')).toBeInTheDocument();
    expect(within(entry('Gas Ltd')).getByText('· bearbeitet')).toBeInTheDocument();
    expect(within(entry('Water Ltd')).getByText('ohne Fälligkeit')).toBeInTheDocument();
    expect(within(entry('Water Ltd')).getByRole('link')).toHaveAttribute('href', '/finance/invoices/someday');
  });

  it('that ticking an invoice should result into paying it', async () => {
    // given
    const { andyInvoice } = await renderPage();
    vi.useRealTimers();

    // when
    await userEvent.click(screen.getByRole('checkbox', { name: 'Power Ltd als bezahlt markieren' }));

    // then
    expect(andyInvoice.POST).toHaveBeenCalledWith('/invoices/{id}/pay', { params: { path: { id: 'overdue' } } });
  });

  it('that choosing paid or cancelled invoices should result into them crossed out', async () => {
    // given
    const { andyInvoice } = await renderPage();
    vi.useRealTimers();
    andyInvoice.GET.mockResolvedValueOnce({
      data: { totalPages: 1, totalCount: 1, items: [item('paid', 'PAID', 'Renew Ltd')] },
      error: undefined,
      response: new Response(),
    });
    andyInvoice.GET.mockResolvedValueOnce({
      data: { totalPages: 1, totalCount: 1, items: [item('cancelled', 'CANCELLED', 'Old Ltd')] },
      error: undefined,
      response: new Response(),
    });

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Bezahlt' }));
    const paid = await screen.findByText('Renew Ltd');
    await userEvent.click(screen.getByRole('button', { name: 'Storniert' }));
    const cancelled = await screen.findByText('Old Ltd');

    // then
    expect(andyInvoice.GET).toHaveBeenCalledWith('/invoices', {
      params: { query: { page: 0, size: 20, status: 'PAID' } },
    });
    expect(paid).not.toBeInTheDocument();
    expect(cancelled.closest('li')).toHaveClass('is-done');
    expect(screen.getByRole('checkbox', { name: 'Old Ltd als bezahlt markieren' })).toBeDisabled();
  });

  it('that a paid invoice should be reopened by ticking it again', async () => {
    // given
    const { andyInvoice } = await renderPage();
    vi.useRealTimers();
    andyInvoice.GET.mockResolvedValueOnce({
      data: { totalPages: 1, totalCount: 1, items: [item('paid', 'PAID', 'Renew Ltd')] },
      error: undefined,
      response: new Response(),
    });
    await userEvent.click(screen.getByRole('button', { name: 'Bezahlt' }));
    await screen.findByText('Renew Ltd');

    // when
    await userEvent.click(screen.getByRole('checkbox', { name: 'Renew Ltd wieder öffnen' }));

    // then
    expect(andyInvoice.POST).toHaveBeenCalledWith('/invoices/{id}/reopen', { params: { path: { id: 'paid' } } });
  });

  it('that loading more should result into the next page', async () => {
    // given
    const { andyInvoice } = await renderPage();
    vi.useRealTimers();

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Mehr laden' }));

    // then
    expect(andyInvoice.GET).toHaveBeenLastCalledWith('/invoices', {
      params: { query: { page: 0, size: 20, status: 'OPEN' } },
    });
  });

  it('that no invoices should result into a hint for the filter', async () => {
    // given
    const fakes = fakeRootStore(undefined, { invoiceList: { items: [], totalPages: 0, totalCount: 0 } });

    // when
    await renderApp('/finance', { rootStore: fakes.rootStore });

    // then
    expect(
      await screen.findByText('Keine offenen Rechnungen. Neue Rechnungen entstehen aus der Schnelleingabe.'),
    ).toBeInTheDocument();
  });

  it('that a failed load should result into an error with retry', async () => {
    // given
    const fakes = fakeRootStore();
    fakes.andyInvoice.GET.mockRejectedValueOnce(new Error('network down'));
    await renderApp('/finance', { rootStore: fakes.rootStore });
    vi.useRealTimers();

    const message = await screen.findByText('Die Rechnungen konnten nicht geladen werden.');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Erneut versuchen' }));

    // then
    expect(fakes.andyInvoice.GET).toHaveBeenCalledTimes(2);
    expect(message).not.toBeInTheDocument();
  });

  it('that a failed status change should result into an error', async () => {
    // given
    const { andyInvoice } = await renderPage();
    vi.useRealTimers();
    andyInvoice.POST.mockRejectedValueOnce(new Error('network down'));

    // when
    await userEvent.click(screen.getByRole('checkbox', { name: 'Water Ltd als bezahlt markieren' }));

    // then
    expect(
      await screen.findByText('Die Rechnung konnte nicht geändert werden. Versuche es gleich noch einmal.'),
    ).toBeInTheDocument();
  });

  it('that an interrupted live connection should result into a hint and leaving into a closed connection', async () => {
    // given
    const { invoicePush, unmount } = await renderPage();

    // when
    act(() => {
      invoicePush.handlers[0]?.onDisconnected();
    });

    // then
    expect(screen.getByText('Live-Aktualisierung unterbrochen – Andy verbindet sich neu.')).toBeInTheDocument();

    // when
    unmount();

    // then
    await waitFor(() => {
      expect(invoicePush.close).toHaveBeenCalledTimes(1);
    });
  });
});
