import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';

import type { InvoiceDto } from '../api';
import { fakeRootStore, INVOICE, renderApp } from '../test';

type InvoiceResponse = Awaited<ReturnType<ReturnType<typeof fakeRootStore>['andyInvoice']['PUT']>>;

const DUE = new Date(2026, 10, 30, 10);
const LOADED: InvoiceDto = { ...INVOICE, data: { ...INVOICE.data, dueDate: DUE.toISOString() } };
const PATH = '/finance/invoices/invoice-1';

function response(invoice: InvoiceDto | undefined, status = 200): InvoiceResponse {
  return { data: invoice, error: undefined, response: new Response(null, { status }) };
}

async function renderPage(invoice: InvoiceDto | null = LOADED) {
  const fakes = fakeRootStore(undefined, { invoice });
  const rendered = await renderApp(PATH, { rootStore: fakes.rootStore });
  return { ...fakes, ...rendered };
}

async function renderLoaded(invoice: InvoiceDto = LOADED) {
  const rendered = await renderPage(invoice);
  await screen.findByRole('heading', { level: 1, name: new RegExp(invoice.data.issuer) });
  return rendered;
}

describe('InvoiceDetailPage', () => {
  it('that opening an invoice should result into its data, status and origin', async () => {
    // when
    const { andyInvoice } = await renderLoaded();

    // then
    expect(andyInvoice.GET).toHaveBeenCalledWith('/invoices/{id}', { params: { path: { id: 'invoice-1' } } });
    expect(screen.getByText('Finanzen & Verträge', { selector: '.invoice-back span' }).closest('a')).toHaveAttribute(
      'href',
      '/finance',
    );
    expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent(/Power Ltd · .*42[.,]50/);
    expect(screen.getByText('Offen')).toBeInTheDocument();
    expect(screen.getByText(/Version 3/)).toBeInTheDocument();
    expect(screen.getByLabelText('Aussteller')).toHaveValue('Power Ltd');
    expect(screen.getByLabelText('Rechnungsnummer')).toHaveValue('R-4711');
    expect(screen.getByLabelText('Betrag')).toHaveValue('42.5');
    expect(screen.getByLabelText('Währung (z. B. EUR)')).toHaveValue('EUR');
    expect(screen.getByLabelText('Beschreibung')).toHaveValue('Electricity for November');
    expect(screen.getByLabelText('Fällig am')).toHaveValue('2026-11-30');
    expect(screen.getByLabelText('Uhrzeit (optional)')).toHaveValue('10:00');
    expect(screen.getByText('Von Andy aus einer Eingabe erkannt')).toBeInTheDocument();
    expect(screen.getByText('Bereich: Privat')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Bezahlt' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Stornieren' })).toBeInTheDocument();
  });

  it('that saving changes should result into an update with the loaded version', async () => {
    // given
    const { andyInvoice } = await renderLoaded();
    const saved: InvoiceDto = {
      data: { ...LOADED.data, issuer: 'Gas Ltd', amount: 12, currency: 'USD', edited: true },
      audit: { ...LOADED.audit, version: 4 },
    };
    andyInvoice.PUT.mockResolvedValueOnce(response(saved));

    // when
    await userEvent.clear(screen.getByLabelText('Aussteller'));
    await userEvent.type(screen.getByLabelText('Aussteller'), '  Gas Ltd ');
    await userEvent.clear(screen.getByLabelText('Betrag'));
    await userEvent.type(screen.getByLabelText('Betrag'), '12,00');
    await userEvent.clear(screen.getByLabelText('Währung (z. B. EUR)'));
    await userEvent.type(screen.getByLabelText('Währung (z. B. EUR)'), 'usd');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(andyInvoice.PUT).toHaveBeenCalledWith('/invoices/{id}', {
      params: { path: { id: 'invoice-1' } },
      body: {
        issuer: 'Gas Ltd',
        amount: 12,
        currency: 'USD',
        invoiceNumber: 'R-4711',
        description: 'Electricity for November',
        dueDate: DUE.toISOString(),
        tags: [],
        version: 3,
      },
    });
    expect(await screen.findByRole('heading', { level: 1, name: /Gas Ltd/ })).toBeInTheDocument();
    expect(
      screen.getByText('Bearbeitet: Neue Analyse-Ergebnisse überschreiben deine Änderungen nicht mehr.'),
    ).toBeInTheDocument();
  });

  it('that removing number, description and due date should result into an update without them', async () => {
    // given
    const { andyInvoice } = await renderLoaded();

    // when
    await userEvent.clear(screen.getByLabelText('Rechnungsnummer'));
    await userEvent.clear(screen.getByLabelText('Beschreibung'));
    await userEvent.clear(screen.getByLabelText('Fällig am'));
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(screen.getByLabelText('Uhrzeit (optional)')).toBeDisabled();
    expect(andyInvoice.PUT).toHaveBeenCalledWith('/invoices/{id}', {
      params: { path: { id: 'invoice-1' } },
      body: { issuer: 'Power Ltd', amount: 42.5, currency: 'EUR', tags: [], version: 3 },
    });
  });

  it('that changing the due date and time should result into the new local time', async () => {
    // given
    const { andyInvoice } = await renderLoaded();

    // when
    await userEvent.clear(screen.getByLabelText('Fällig am'));
    await userEvent.type(screen.getByLabelText('Fällig am'), '2026-12-05');
    await userEvent.clear(screen.getByLabelText('Uhrzeit (optional)'));
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(andyInvoice.PUT).toHaveBeenCalledWith(
      '/invoices/{id}',
      expect.objectContaining({
        body: expect.objectContaining({ dueDate: new Date(2026, 11, 5).toISOString() }) as unknown,
      }),
    );
  });

  it('that an invoice without optional fields should result into empty fields and a time once a date is set', async () => {
    // given
    const bare = { ...LOADED.data };
    delete bare.description;
    delete bare.dueDate;
    delete bare.invoiceNumber;
    await renderLoaded({ ...LOADED, data: bare });

    // then
    expect(screen.getByLabelText('Rechnungsnummer')).toHaveValue('');
    expect(screen.getByLabelText('Fällig am')).toHaveValue('');
    expect(screen.getByLabelText('Uhrzeit (optional)')).toBeDisabled();

    // when
    await userEvent.type(screen.getByLabelText('Fällig am'), '2026-12-05');

    await userEvent.type(screen.getByLabelText('Uhrzeit (optional)'), '08:30');
    await userEvent.type(screen.getByLabelText('Rechnungsnummer'), 'X-1');
    await userEvent.click(screen.getByRole('button', { name: 'Verwerfen' }));

    // then
    expect(screen.getByLabelText('Uhrzeit (optional)')).toBeDisabled();
    expect(screen.getByLabelText('Rechnungsnummer')).toHaveValue('');
    expect(screen.getByLabelText('Beschreibung')).toHaveValue('');
  });

  it('that an invoice of a project should keep the project when it is saved', async () => {
    // given
    const { andyInvoice } = await renderLoaded({ ...LOADED, data: { ...LOADED.data, projectId: 'move' } });

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(andyInvoice.PUT).toHaveBeenCalledWith(
      '/invoices/{id}',
      expect.objectContaining({ body: expect.objectContaining({ projectId: 'move' }) as unknown }),
    );
  });

  it.each([
    [
      'without an issuer',
      async () => userEvent.clear(screen.getByLabelText('Aussteller')),
      'Bitte gib den Aussteller ein.',
    ],
    [
      'without an amount',
      async () => userEvent.clear(screen.getByLabelText('Betrag')),
      'Bitte gib einen Betrag (0 oder mehr) und eine dreistellige Währung ein.',
    ],
    [
      'with a negative amount',
      async () => {
        await userEvent.clear(screen.getByLabelText('Betrag'));
        await userEvent.type(screen.getByLabelText('Betrag'), '-1');
      },
      'Bitte gib einen Betrag (0 oder mehr) und eine dreistellige Währung ein.',
    ],
    [
      'with text as amount',
      async () => {
        await userEvent.clear(screen.getByLabelText('Betrag'));
        await userEvent.type(screen.getByLabelText('Betrag'), 'much');
      },
      'Bitte gib einen Betrag (0 oder mehr) und eine dreistellige Währung ein.',
    ],
    [
      'with a short currency',
      async () => {
        await userEvent.clear(screen.getByLabelText('Währung (z. B. EUR)'));
        await userEvent.type(screen.getByLabelText('Währung (z. B. EUR)'), 'EU');
      },
      'Bitte gib einen Betrag (0 oder mehr) und eine dreistellige Währung ein.',
    ],
  ])('that saving %s should result into a hint and no update', async (_name, change, hint) => {
    // given
    const { andyInvoice } = await renderLoaded();
    await change();

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(await screen.findByText(hint)).toBeInTheDocument();
    expect(andyInvoice.PUT).not.toHaveBeenCalled();
  });

  it('that typing after a hint should remove the hint and discarding should restore the stored values', async () => {
    // given
    await renderLoaded();
    await userEvent.clear(screen.getByLabelText('Aussteller'));
    await userEvent.clear(screen.getByLabelText('Betrag'));
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));
    await screen.findByText('Bitte gib den Aussteller ein.');

    // when
    await userEvent.type(screen.getByLabelText('Aussteller'), 'X');
    await userEvent.type(screen.getByLabelText('Betrag'), '1');
    await userEvent.type(screen.getByLabelText('Währung (z. B. EUR)'), 'a');

    // then
    expect(screen.queryByText('Bitte gib den Aussteller ein.')).toBeNull();

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Verwerfen' }));

    // then
    expect(screen.getByLabelText('Aussteller')).toHaveValue('Power Ltd');
    expect(screen.getByLabelText('Betrag')).toHaveValue('42.5');
    expect(screen.getByLabelText('Währung (z. B. EUR)')).toHaveValue('EUR');
  });

  it('that a conflict should result into a hint that reloads the current version', async () => {
    // given
    const { andyInvoice } = await renderLoaded();
    andyInvoice.PUT.mockResolvedValueOnce(response(undefined, 409));
    await userEvent.type(screen.getByLabelText('Aussteller'), ' now');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));
    await screen.findByText('Die Rechnung wurde inzwischen geändert.');
    andyInvoice.GET.mockResolvedValueOnce(
      response({
        ...LOADED,
        data: { ...LOADED.data, issuer: 'Changed elsewhere' },
        audit: { ...LOADED.audit, version: 5 },
      }),
    );

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Neu laden' }));

    // then
    expect(await screen.findByRole('heading', { level: 1, name: /Changed elsewhere/ })).toBeInTheDocument();
    expect(screen.getByLabelText('Aussteller')).toHaveValue('Changed elsewhere');
    expect(screen.queryByText('Die Rechnung wurde inzwischen geändert.')).toBeNull();
  });

  it.each([
    [400, 'Andy konnte die Änderungen nicht annehmen. Prüfe die Eingaben und versuche es erneut.'],
    [500, 'Speichern fehlgeschlagen. Deine Eingaben bleiben erhalten – versuche es gleich noch einmal.'],
  ])('that a status %i while saving should result into an error and kept input', async (status, message) => {
    // given
    const { andyInvoice } = await renderLoaded();
    andyInvoice.PUT.mockResolvedValueOnce(response(undefined, status));
    await userEvent.type(screen.getByLabelText('Aussteller'), ' now');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(await screen.findByText(message)).toBeInTheDocument();
    expect(screen.getByLabelText('Aussteller')).toHaveValue('Power Ltd now');
  });

  it('that paying should result into a paid invoice that can be reopened', async () => {
    // given
    const { andyInvoice } = await renderLoaded();
    const paid: InvoiceDto = {
      data: { ...LOADED.data, status: 'PAID', paidDate: '2026-11-26T14:00:00Z', edited: true },
      audit: { ...LOADED.audit, version: 4 },
    };
    andyInvoice.POST.mockResolvedValueOnce(response(paid));

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Bezahlt' }));

    // then
    expect(andyInvoice.POST).toHaveBeenCalledWith('/invoices/{id}/pay', { params: { path: { id: 'invoice-1' } } });
    expect(await screen.findByRole('button', { name: 'Wieder öffnen' })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Stornieren' })).toBeNull();
    expect(screen.getByText('Bezahlt', { selector: '.tag' })).toBeInTheDocument();
    expect(screen.getByText(/bezahlt 26\.11\.2026/)).toBeInTheDocument();

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Wieder öffnen' }));

    // then
    expect(andyInvoice.POST).toHaveBeenLastCalledWith('/invoices/{id}/reopen', {
      params: { path: { id: 'invoice-1' } },
    });
  });

  it('that cancelling should result into a cancelled invoice', async () => {
    // given
    const { andyInvoice } = await renderLoaded();
    const cancelled: InvoiceDto = {
      data: { ...LOADED.data, status: 'CANCELLED', edited: true },
      audit: { ...LOADED.audit, version: 4 },
    };
    andyInvoice.POST.mockResolvedValueOnce(response(cancelled));

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Stornieren' }));

    // then
    expect(andyInvoice.POST).toHaveBeenCalledWith('/invoices/{id}/cancel', { params: { path: { id: 'invoice-1' } } });
    expect(await screen.findByRole('button', { name: 'Wieder öffnen' })).toBeInTheDocument();
    expect(screen.getByText('Storniert', { selector: '.tag' })).toBeInTheDocument();
  });

  it('that a failed status change should result into an error', async () => {
    // given
    const { andyInvoice } = await renderLoaded();
    andyInvoice.POST.mockResolvedValueOnce(response(undefined, 500));

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Bezahlt' }));

    // then
    expect(
      await screen.findByText('Der Status konnte nicht geändert werden. Versuche es gleich noch einmal.'),
    ).toBeInTheDocument();
  });

  it('that an unknown invoice should result into a not found hint', async () => {
    // when
    await renderPage(null);

    // then
    expect(await screen.findByRole('heading', { name: 'Rechnung nicht gefunden' })).toBeInTheDocument();
  });

  it('that a failed load should result into an error with retry', async () => {
    // given
    const fakes = fakeRootStore();
    fakes.andyInvoice.GET.mockRejectedValueOnce(new Error('network down'));
    await renderApp(PATH, { rootStore: fakes.rootStore });
    const alert = await screen.findByRole('alert');
    const message = within(alert).getByText('Die Rechnung konnte nicht geladen werden.');

    // when
    await userEvent.click(within(alert).getByRole('button', { name: 'Erneut versuchen' }));

    // then
    expect(await screen.findByRole('heading', { level: 1, name: /Power Ltd/ })).toBeInTheDocument();
    expect(message).not.toBeInTheDocument();
  });

  it('that loading should result into a progress bar', async () => {
    // given
    const fakes = fakeRootStore();
    fakes.andyInvoice.GET.mockReturnValueOnce(new Promise(() => undefined));

    // when
    await renderApp(PATH, { rootStore: fakes.rootStore });

    // then
    expect(screen.getByRole('progressbar')).toBeInTheDocument();
  });

  it('that an invoice from an email should result into the source with sender and subject', async () => {
    // given
    const invoice = {
      ...INVOICE,
      data: {
        ...INVOICE.data,
        origin: { source: 'MAIL', from: 'Power company <billing@power.test>', subject: 'Invoice 4711' },
      },
    } as const;
    const fakes = fakeRootStore(undefined, { invoice });

    // when
    await renderApp(PATH, { rootStore: fakes.rootStore });

    // then
    expect(await screen.findByText('Aus einer E-Mail erkannt')).toBeInTheDocument();
    expect(screen.getByText('Von: Power company <billing@power.test>')).toBeInTheDocument();
    expect(screen.getByText('Betreff: Invoice 4711')).toBeInTheDocument();
  });
});
