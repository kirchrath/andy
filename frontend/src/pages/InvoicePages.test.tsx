import { act, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';

import type { InvoiceDto } from '../api';
import { CONTRACT, fakeRootStore, INVOICE, renderApp } from '../test';

function failure(status: number) {
  return { data: undefined, error: undefined, response: new Response(null, { status }) } as never;
}

const PAID: InvoiceDto = {
  id: 'invoice-2',
  data: { ...INVOICE.data, sender: 'Water company', status: 'PAID', paidDate: '2026-11-20', dueDate: '2099-01-01' },
  audit: INVOICE.audit,
};

async function renderDetail(invoice: InvoiceDto = INVOICE) {
  const fakes = fakeRootStore(undefined, { invoice, contractList: { items: [CONTRACT] } });
  const rendered = await renderApp('/finance/invoices/invoice-1', { rootStore: fakes.rootStore });
  await screen.findByRole('heading', { level: 1, name: invoice.data.sender });
  return { ...fakes, ...rendered };
}

describe('InvoiceListPage', () => {
  it('that opening the invoices should result into the open ones with an overdue due date', async () => {
    // given
    const fakes = fakeRootStore(undefined, { invoiceList: { items: [INVOICE, PAID] } });

    // when
    await renderApp('/finance/invoices', { rootStore: fakes.rootStore });

    // then
    const entry = await screen.findByRole('link', { name: /Power company/ });
    expect(entry).toHaveAttribute('href', '/finance/invoices/invoice-1');
    expect(within(entry).getByText('fällig 30.11.2026')).toHaveClass('has-text-danger');
    expect(within(entry).getByText('R-2026-11')).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: /Water company/ })).toBeNull();
    expect(screen.getByText('1 Rechnungen')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Rechnungen' })).toHaveClass('active');
    expect(screen.getByRole('link', { name: /Neue Rechnung/ })).toHaveAttribute('href', '/finance/invoices/new');
  });

  it('that the filter should result into the invoices of the status and an empty hint', async () => {
    // given
    const fakes = fakeRootStore(undefined, { invoiceList: { items: [INVOICE, PAID] } });
    await renderApp('/finance/invoices', { rootStore: fakes.rootStore });
    await screen.findByRole('link', { name: /Power company/ });

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Bezahlt' }));

    // then
    const entry = screen.getByRole('link', { name: /Water company/ });
    expect(entry.closest('li')).toHaveClass('is-archived');
    expect(within(entry).getByText('fällig 01.01.2099')).not.toHaveClass('has-text-danger');
    expect(screen.queryByRole('link', { name: /Power company/ })).toBeNull();

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Alle' }));

    // then
    expect(screen.getAllByRole('link', { name: /company/ })).toHaveLength(2);

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Storniert' }));

    // then
    expect(screen.getByText('Keine stornierten Rechnungen.')).toBeInTheDocument();
  });

  it('that an invoice without details should result into a plain entry', async () => {
    // given
    const bare: InvoiceDto = {
      id: 'invoice-3',
      data: { sender: 'Bare', status: 'OPEN', edited: false, deleted: false },
      audit: INVOICE.audit,
    };
    const fakes = fakeRootStore(undefined, { invoiceList: { items: [bare] } });

    // when
    await renderApp('/finance/invoices', { rootStore: fakes.rootStore });

    // then
    const entry = await screen.findByRole('link', { name: /Bare/ });
    expect(within(entry).queryByText(/fällig/)).toBeNull();
  });

  it('that a failing load should result into an error with retry and an interruption into a hint', async () => {
    // given
    const fakes = fakeRootStore(undefined, { invoiceList: { items: [INVOICE] } });
    fakes.andyInvoice.GET.mockResolvedValueOnce(failure(500));
    const { router } = await renderApp('/finance/invoices', { rootStore: fakes.rootStore });

    // when
    await userEvent.click(await screen.findByRole('button', { name: 'Erneut versuchen' }));
    await screen.findByRole('link', { name: /Power company/ });
    act(() => {
      fakes.invoicePush.handlers[0]?.onDisconnected();
    });

    // then
    expect(screen.getByRole('status')).toHaveTextContent('Live-Aktualisierung ist unterbrochen');

    // when
    await act(() => router.navigate('/tasks'));

    // then
    expect(fakes.invoicePush.close).toHaveBeenCalledTimes(1);
  });

  it('that no invoices should result into a hint', async () => {
    // when
    await renderApp('/finance/invoices');

    // then
    expect(await screen.findByText('Keine offenen Rechnungen.')).toBeInTheDocument();
  });
});

describe('InvoiceDetailPage', () => {
  it('that opening an invoice should result into its data, the contract and its status', async () => {
    // when
    const { andyInvoice, andyContract } = await renderDetail();

    // then
    expect(andyInvoice.GET).toHaveBeenCalledWith('/invoices/{id}', { params: { path: { id: 'invoice-1' } } });
    expect(andyContract.GET).toHaveBeenCalledWith('/contracts');
    expect(screen.getByText('Rechnungen', { selector: '.element-back span' }).closest('a')).toHaveAttribute(
      'href',
      '/finance/invoices',
    );
    expect(screen.getByLabelText('Absender')).toHaveValue('Power company');
    expect(screen.getByLabelText('Betrag')).toHaveValue(59.9);
    expect(await screen.findByRole('option', { name: 'Electricity' })).toBeInTheDocument();
    expect(screen.getByLabelText('Vertrag')).toHaveValue('contract-1');
    expect(screen.getByRole('link', { name: 'Zum Vertrag' })).toHaveAttribute('href', '/finance/contracts/contract-1');
  });

  it('that saving should result into an update with the loaded version and without empty fields', async () => {
    // given
    const { andyInvoice } = await renderDetail();
    await screen.findByRole('option', { name: 'Electricity' });

    // when
    await userEvent.clear(screen.getByLabelText('Rechnungsnummer'));
    await userEvent.clear(screen.getByLabelText('Währung (z. B. EUR)'));
    await userEvent.type(screen.getByLabelText('Währung (z. B. EUR)'), 'usd');
    await userEvent.selectOptions(screen.getByLabelText('Vertrag'), '');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(andyInvoice.PUT).toHaveBeenCalledWith('/invoices/{id}', {
      params: { path: { id: 'invoice-1' } },
      body: {
        content: {
          sender: 'Power company',
          amount: 59.9,
          currency: 'USD',
          invoiceDate: '2026-11-01',
          dueDate: '2026-11-30',
        },
        version: 2,
      },
    });
  });

  it('that saving without a sender should result into a hint and no update', async () => {
    // given
    const { andyInvoice } = await renderDetail();

    // when
    await userEvent.clear(screen.getByLabelText('Absender'));
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(screen.getByText('Bitte gib einen Absender ein.')).toBeInTheDocument();
    expect(andyInvoice.PUT).not.toHaveBeenCalled();

    // when
    await userEvent.type(screen.getByLabelText('Absender'), 'x');

    // then
    expect(screen.queryByText('Bitte gib einen Absender ein.')).toBeNull();
  });

  it('that a conflict should result into a notice and a reload', async () => {
    // given
    const { andyInvoice } = await renderDetail();
    andyInvoice.PUT.mockResolvedValueOnce(failure(409));

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));
    await userEvent.click(await screen.findByRole('button', { name: 'Neu laden' }));

    // then
    expect(andyInvoice.GET).toHaveBeenCalledTimes(2);
  });

  it('that paying and cancelling an open invoice should result into requests', async () => {
    // given
    const { andyInvoice } = await renderDetail();

    // when
    await userEvent.click(screen.getByRole('button', { name: /^Bezahlt$/ }));
    await userEvent.click(screen.getByRole('button', { name: /^Stornieren$/ }));

    // then
    expect(andyInvoice.POST).toHaveBeenNthCalledWith(1, '/invoices/{id}/pay', {
      params: { path: { id: 'invoice-1' } },
    });
    expect(andyInvoice.POST).toHaveBeenNthCalledWith(2, '/invoices/{id}/cancel', {
      params: { path: { id: 'invoice-1' } },
    });
  });

  it('that reopening a paid invoice should result into a request and its paid date', async () => {
    // given
    const { andyInvoice } = await renderDetail({ ...PAID, id: 'invoice-1' });

    // when
    await userEvent.click(screen.getByRole('button', { name: /Wieder öffnen/ }));

    // then
    expect(screen.getByText('bezahlt am 20.11.2026')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /^Stornieren$/ })).toBeNull();
    expect(andyInvoice.POST).toHaveBeenCalledWith('/invoices/{id}/reopen', {
      params: { path: { id: 'invoice-1' } },
    });
  });

  it('that an invoice without a contract should result into no link', async () => {
    // when
    const data = Object.fromEntries(
      Object.entries(INVOICE.data).filter(([key]) => key !== 'contractId'),
    ) as InvoiceDto['data'];
    await renderDetail({ ...INVOICE, data });

    // then
    expect(screen.queryByRole('link', { name: 'Zum Vertrag' })).toBeNull();
  });

  it('that deleting should need a confirmation and result into the list', async () => {
    // given
    const { andyInvoice, router } = await renderDetail();

    // when
    await userEvent.click(screen.getByRole('button', { name: /^Löschen$/ }));
    await userEvent.click(screen.getByRole('button', { name: 'Ja, löschen' }));

    // then
    expect(andyInvoice.DELETE).toHaveBeenCalledWith('/invoices/{id}', { params: { path: { id: 'invoice-1' } } });
    expect(router.state.location.pathname).toBe('/finance/invoices');
  });

  it('that a refused deletion should result into a notice and stay on the page', async () => {
    // given
    const { andyInvoice, router } = await renderDetail();
    andyInvoice.DELETE.mockResolvedValueOnce(failure(500));

    // when
    await userEvent.click(screen.getByRole('button', { name: /^Löschen$/ }));
    await userEvent.click(screen.getByRole('button', { name: 'Ja, löschen' }));

    // then
    expect(await screen.findByRole('alert')).toHaveTextContent('Speichern fehlgeschlagen');
    expect(router.state.location.pathname).toBe('/finance/invoices/invoice-1');
  });

  it('that a failing load should result into an error with retry', async () => {
    // given
    const fakes = fakeRootStore(undefined, { invoice: INVOICE });
    fakes.andyInvoice.GET.mockResolvedValueOnce(failure(500));
    await renderApp('/finance/invoices/invoice-1', { rootStore: fakes.rootStore });

    // when
    await userEvent.click(await screen.findByRole('button', { name: 'Erneut versuchen' }));

    // then
    expect(await screen.findByRole('heading', { level: 1, name: 'Power company' })).toBeInTheDocument();
  });

  it('that a missing invoice should result into a not found message', async () => {
    // given
    const fakes = fakeRootStore(undefined, { invoice: null });

    // when
    await renderApp('/finance/invoices/missing', { rootStore: fakes.rootStore });

    // then
    expect(await screen.findByRole('heading', { name: 'Nicht gefunden' })).toBeInTheDocument();
  });
});

describe('InvoiceNewPage', () => {
  it('that a contract in the address should result into its preselection and a created invoice', async () => {
    // given
    const fakes = fakeRootStore(undefined, { invoice: INVOICE, contractList: { items: [CONTRACT] } });
    const { router } = await renderApp('/finance/invoices/new?contract=contract-1', { rootStore: fakes.rootStore });
    await screen.findByRole('option', { name: 'Electricity' });

    // when
    await userEvent.type(screen.getByLabelText('Absender'), 'Power company');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(fakes.andyInvoice.POST).toHaveBeenCalledWith('/invoices', {
      body: { sender: 'Power company', contractId: 'contract-1' },
    });
    await screen.findByRole('heading', { level: 1, name: 'Power company' });
    expect(router.state.location.pathname).toBe('/finance/invoices/invoice-1');
  });

  it('that a refused invoice should result into a notice and stay on the page', async () => {
    // given
    const fakes = fakeRootStore(undefined, { invoice: INVOICE });
    fakes.andyInvoice.POST.mockResolvedValueOnce(failure(400));
    const { router } = await renderApp('/finance/invoices/new', { rootStore: fakes.rootStore });

    // when
    await userEvent.type(await screen.findByLabelText('Absender'), 'x');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(await screen.findByRole('alert')).toHaveTextContent('Andy konnte die Änderungen nicht annehmen');
    expect(router.state.location.pathname).toBe('/finance/invoices/new');
  });

  it('that a conflict on a new invoice should result into a notice that can be dismissed by reloading', async () => {
    // given
    const fakes = fakeRootStore(undefined, { invoice: INVOICE });
    fakes.andyInvoice.POST.mockResolvedValueOnce(failure(409));
    await renderApp('/finance/invoices/new', { rootStore: fakes.rootStore });
    await userEvent.type(await screen.findByLabelText('Absender'), 'x');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // when
    await userEvent.click(await screen.findByRole('button', { name: 'Neu laden' }));

    // then
    expect(screen.queryByRole('alert')).toBeNull();
  });
});
