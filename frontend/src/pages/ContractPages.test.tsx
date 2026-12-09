import { act, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';

import type { ContractDto } from '../api';
import { CONTRACT, fakeRootStore, INVOICE, renderApp } from '../test';

function failure(status: number) {
  return { data: undefined, error: undefined, response: new Response(null, { status }) } as never;
}

const CONTRACT_CONTENT = {
  contractNumber: 'C-4711',
  startDate: '2025-01-01',
  durationMonths: 12,
  noticeAmount: 3,
  costAmount: 59.9,
  leadWeeks: 4,
};

async function renderDetail(contract: ContractDto = CONTRACT, options: Parameters<typeof fakeRootStore>[1] = {}) {
  const fakes = fakeRootStore(undefined, { contract, invoiceList: { items: [INVOICE] }, ...options });
  const rendered = await renderApp('/finance/contracts/contract-1', { rootStore: fakes.rootStore });
  await screen.findByRole('heading', { level: 1, name: contract.data.title });
  return { ...fakes, ...rendered };
}

describe('ContractListPage', () => {
  it('that opening the finance area should result into the contracts with tabs and a link to new', async () => {
    // given
    const fakes = fakeRootStore(undefined, { contractList: { items: [CONTRACT] } });

    // when
    const { router } = await renderApp('/finance', { rootStore: fakes.rootStore });

    // then
    expect(await screen.findByRole('link', { name: /Electricity/ })).toHaveAttribute(
      'href',
      '/finance/contracts/contract-1',
    );
    expect(router.state.location.pathname).toBe('/finance/contracts');
    expect(fakes.andyContract.GET).toHaveBeenCalledWith('/contracts');
    expect(screen.getByRole('link', { name: 'Verträge' })).toHaveClass('active');
    expect(screen.getByRole('link', { name: 'Rechnungen' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /Neuer Vertrag/ })).toHaveAttribute('href', '/finance/contracts/new');
    expect(screen.getByText('1 Verträge')).toBeInTheDocument();
    expect(screen.getByText('Power company')).toBeInTheDocument();
    expect(screen.getByText(/59,90/)).toBeInTheDocument();
    expect(screen.getByText('Kündigen bis 30.09.2026')).toBeInTheDocument();
  });

  it('that ended contracts and contracts without details should result into a plain entry', async () => {
    // given
    const ended: ContractDto = {
      id: 'contract-2',
      data: {
        title: 'Old',
        status: 'ENDED',
        leadWeeks: 4,
        cancellationDateSetByMember: false,
        edited: false,
        deleted: false,
      },
      audit: CONTRACT.audit,
    };
    const fakes = fakeRootStore(undefined, { contractList: { items: [ended] } });

    // when
    await renderApp('/finance/contracts', { rootStore: fakes.rootStore });

    // then
    const entry = (await screen.findByRole('link', { name: /Old/ })).closest('li');
    expect(entry).toHaveClass('is-archived');
    expect(within(entry as HTMLElement).getByText('Beendet')).toBeInTheDocument();
    expect(within(entry as HTMLElement).queryByText(/Kündigen bis/)).toBeNull();
  });

  it('that no contracts should result into a hint', async () => {
    // when
    await renderApp('/finance/contracts');

    // then
    expect(await screen.findByText('Noch keine Verträge.')).toBeInTheDocument();
  });

  it('that a failing load should result into an error with retry', async () => {
    // given
    const fakes = fakeRootStore(undefined, { contractList: { items: [CONTRACT] } });
    fakes.andyContract.GET.mockResolvedValueOnce(failure(500));
    await renderApp('/finance/contracts', { rootStore: fakes.rootStore });

    // when
    await userEvent.click(await screen.findByRole('button', { name: 'Erneut versuchen' }));

    // then
    expect(await screen.findByRole('link', { name: /Electricity/ })).toBeInTheDocument();
  });

  it('that an interrupted live connection should result into a hint and a signal into a reload', async () => {
    // given
    const fakes = fakeRootStore(undefined, { contractList: { items: [CONTRACT] } });
    const { router } = await renderApp('/finance/contracts', { rootStore: fakes.rootStore });
    await screen.findByRole('link', { name: /Electricity/ });

    // when
    act(() => {
      fakes.contractPush.handlers[0]?.onDisconnected();
    });

    // then
    expect(screen.getByRole('status')).toHaveTextContent('Live-Aktualisierung ist unterbrochen');

    // when
    await act(() => router.navigate('/tasks'));

    // then
    expect(fakes.contractPush.close).toHaveBeenCalledTimes(1);
  });
});

describe('ContractDetailPage', () => {
  it('that opening a contract should result into its data and status', async () => {
    // when
    const { andyContract } = await renderDetail();

    // then
    expect(andyContract.GET).toHaveBeenCalledWith('/contracts/{id}', { params: { path: { id: 'contract-1' } } });
    expect(screen.getByText('Verträge', { selector: '.element-back span' }).closest('a')).toHaveAttribute(
      'href',
      '/finance/contracts',
    );
    expect(screen.getByLabelText('Bezeichnung')).toHaveValue('Electricity');
    expect(screen.getByLabelText('Anbieter')).toHaveValue('Power company');
    expect(screen.getByLabelText('Laufzeit (Monate)')).toHaveValue(12);
    expect(screen.getByLabelText('Einheit der Frist')).toHaveValue('MONTHS');
    expect(screen.getByLabelText('Kündigungstermin (manuell)')).toHaveValue('');
    expect(screen.getByText('Kündigen bis 30.09.2026 · 59,90 €'.split(' · ')[0] as string)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /R-2026-11/ })).toHaveAttribute('href', '/finance/invoices/invoice-1');
  });

  it('that a manual cancellation date and no invoices should result into their fields and hints', async () => {
    // given
    const manual: ContractDto = {
      ...CONTRACT,
      data: { ...CONTRACT.data, cancellationDateSetByMember: true, endDate: '2027-01-01', status: 'TERMINATED' },
    };

    // when
    await renderDetail(manual, { invoiceList: { items: [] } });

    // then
    expect(screen.getByLabelText('Kündigungstermin (manuell)')).toHaveValue('2026-09-30');
    expect(screen.getByText(/endet am 01.01.2027/)).toBeInTheDocument();
    expect(screen.getByText('Zu diesem Vertrag gibt es noch keine Rechnungen.')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Wieder aktivieren/ })).toBeInTheDocument();
  });

  it('that a contract without a cancellation date should result into a hint', async () => {
    // given
    const bare: ContractDto = {
      ...CONTRACT,
      data: {
        title: 'Bare',
        status: 'ACTIVE',
        leadWeeks: 4,
        cancellationDateSetByMember: false,
        edited: false,
        deleted: false,
      },
    };

    // when
    await renderDetail(bare);

    // then
    expect(screen.getByText('Kein Kündigungstermin bekannt.')).toBeInTheDocument();
  });

  it('that saving should result into an update with the loaded version and the changed content', async () => {
    // given
    const { andyContract } = await renderDetail();
    const saved: ContractDto = {
      ...CONTRACT,
      data: { ...CONTRACT.data, title: 'Electricity 2' },
      audit: { ...CONTRACT.audit, version: 4 },
    };
    andyContract.PUT.mockResolvedValueOnce({ data: saved, error: undefined, response: new Response() });

    // when
    await userEvent.clear(screen.getByLabelText('Bezeichnung'));
    await userEvent.type(screen.getByLabelText('Bezeichnung'), 'Electricity 2');
    await userEvent.clear(screen.getByLabelText('Währung (z. B. EUR)'));
    await userEvent.type(screen.getByLabelText('Währung (z. B. EUR)'), 'usd');
    await userEvent.clear(screen.getByLabelText('Anbieter'));
    await userEvent.selectOptions(screen.getByLabelText('Zahlungsrhythmus'), 'YEARLY');
    await userEvent.selectOptions(screen.getByLabelText('Einheit der Frist'), 'DAYS');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(andyContract.PUT).toHaveBeenCalledWith('/contracts/{id}', {
      params: { path: { id: 'contract-1' } },
      body: {
        content: {
          ...CONTRACT_CONTENT,
          title: 'Electricity 2',
          costCurrency: 'USD',
          costInterval: 'YEARLY',
          noticeUnit: 'DAYS',
        },
        version: 3,
      },
    });
    const [, request] = andyContract.PUT.mock.calls[0] as unknown as [string, { body: { content: object } }];
    expect(request.body.content).not.toHaveProperty('provider');
    expect(await screen.findByRole('heading', { level: 1, name: 'Electricity 2' })).toBeInTheDocument();
  });

  it('that saving without a title should result into a hint and no update', async () => {
    // given
    const { andyContract } = await renderDetail();

    // when
    await userEvent.clear(screen.getByLabelText('Bezeichnung'));
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(screen.getByText('Bitte gib eine Bezeichnung ein.')).toBeInTheDocument();
    expect(andyContract.PUT).not.toHaveBeenCalled();

    // when
    await userEvent.type(screen.getByLabelText('Bezeichnung'), 'x');

    // then
    expect(screen.queryByText('Bitte gib eine Bezeichnung ein.')).toBeNull();
  });

  it.each([
    [409, 'Der Eintrag wurde inzwischen geändert.'],
    [400, 'Andy konnte die Änderungen nicht annehmen'],
    [500, 'Speichern fehlgeschlagen'],
  ])('that a refusal with status %s should result into its notice', async (status, text) => {
    // given
    const { andyContract } = await renderDetail();
    andyContract.PUT.mockResolvedValueOnce(failure(status));

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(await screen.findByRole('alert')).toHaveTextContent(text);
    if (status === 409) {
      // when
      await userEvent.click(screen.getByRole('button', { name: 'Neu laden' }));

      // then
      expect(andyContract.GET).toHaveBeenCalledTimes(2);
    }
  });

  it('that terminating should result into a request with the chosen end date and cancelling into none', async () => {
    // given
    const { andyContract } = await renderDetail();

    // when
    await userEvent.click(screen.getByRole('button', { name: /^Kündigen$/ }));
    await userEvent.click(screen.getByRole('button', { name: 'Abbrechen' }));

    // then
    expect(screen.queryByLabelText('Ende am')).toBeNull();

    // when
    await userEvent.click(screen.getByRole('button', { name: /^Kündigen$/ }));
    await userEvent.clear(screen.getByLabelText('Ende am'));

    // then
    expect(screen.getByRole('button', { name: 'Vertrag beenden' })).toBeDisabled();

    // when
    await userEvent.type(screen.getByLabelText('Ende am'), '2026-12-31');
    await userEvent.click(screen.getByRole('button', { name: 'Vertrag beenden' }));

    // then
    expect(andyContract.POST).toHaveBeenCalledWith('/contracts/{id}/terminate', {
      params: { path: { id: 'contract-1' } },
      body: { endDate: '2026-12-31' },
    });
  });

  it('that reactivating a terminated contract should result into a request', async () => {
    // given
    const { andyContract } = await renderDetail({ ...CONTRACT, data: { ...CONTRACT.data, status: 'TERMINATED' } });

    // when
    await userEvent.click(screen.getByRole('button', { name: /Wieder aktivieren/ }));

    // then
    expect(andyContract.POST).toHaveBeenCalledWith('/contracts/{id}/reactivate', {
      params: { path: { id: 'contract-1' } },
    });
  });

  it('that deleting should need a confirmation and result into the list', async () => {
    // given
    const { andyContract, router } = await renderDetail();

    // when
    await userEvent.click(screen.getByRole('button', { name: /^Löschen$/ }));
    await userEvent.click(screen.getByRole('button', { name: 'Abbrechen' }));

    // then
    expect(andyContract.DELETE).not.toHaveBeenCalled();

    // when
    await userEvent.click(screen.getByRole('button', { name: /^Löschen$/ }));
    await userEvent.click(screen.getByRole('button', { name: 'Ja, löschen' }));

    // then
    expect(andyContract.DELETE).toHaveBeenCalledWith('/contracts/{id}', { params: { path: { id: 'contract-1' } } });
    expect(router.state.location.pathname).toBe('/finance/contracts');
  });

  it('that a refused deletion should result into a notice and stay on the page', async () => {
    // given
    const { andyContract, router } = await renderDetail();
    andyContract.DELETE.mockResolvedValueOnce(failure(500));

    // when
    await userEvent.click(screen.getByRole('button', { name: /^Löschen$/ }));
    await userEvent.click(screen.getByRole('button', { name: 'Ja, löschen' }));

    // then
    expect(await screen.findByRole('alert')).toHaveTextContent('Speichern fehlgeschlagen');
    expect(router.state.location.pathname).toBe('/finance/contracts/contract-1');
  });

  it('that a missing contract should result into a not found message', async () => {
    // given
    const fakes = fakeRootStore(undefined, { contract: null });

    // when
    await renderApp('/finance/contracts/missing', { rootStore: fakes.rootStore });

    // then
    expect(await screen.findByRole('heading', { name: 'Nicht gefunden' })).toBeInTheDocument();
  });

  it('that a failing load should result into an error with retry', async () => {
    // given
    const fakes = fakeRootStore(undefined, { contract: CONTRACT });
    fakes.andyContract.GET.mockResolvedValueOnce(failure(500));
    await renderApp('/finance/contracts/contract-1', { rootStore: fakes.rootStore });

    // when
    await userEvent.click(await screen.findByRole('button', { name: 'Erneut versuchen' }));

    // then
    expect(await screen.findByRole('heading', { level: 1, name: 'Electricity' })).toBeInTheDocument();
  });
});

describe('ContractDetailPage invoices', () => {
  it('that invoices without number and amount should result into the sender', async () => {
    // given
    const bare = {
      ...INVOICE,
      data: { sender: 'Bare sender', status: 'PAID' as const, contractId: 'contract-1', edited: false, deleted: false },
    };

    // when
    await renderDetail(CONTRACT, { invoiceList: { items: [bare] } });

    // then
    expect(screen.getByRole('link', { name: /Bare sender/ })).toBeInTheDocument();
  });
});

describe('ContractNewPage', () => {
  it('that filling in the title should result into a created contract and its page', async () => {
    // given
    const fakes = fakeRootStore(undefined, { contract: CONTRACT });
    const { router } = await renderApp('/finance/contracts/new', { rootStore: fakes.rootStore });

    // when
    await userEvent.type(await screen.findByLabelText('Bezeichnung'), ' Electricity ');
    await userEvent.type(screen.getByLabelText('Laufzeit (Monate)'), '12');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(fakes.andyContract.POST).toHaveBeenCalledWith('/contracts', {
      body: { title: 'Electricity', durationMonths: 12 },
    });
    await screen.findByRole('heading', { level: 1, name: 'Electricity' });
    expect(router.state.location.pathname).toBe('/finance/contracts/contract-1');
  });

  it('that a refused contract should result into a notice and stay on the page', async () => {
    // given
    const fakes = fakeRootStore(undefined, { contract: CONTRACT });
    fakes.andyContract.POST.mockResolvedValueOnce(failure(400));
    const { router } = await renderApp('/finance/contracts/new', { rootStore: fakes.rootStore });

    // when
    await userEvent.type(await screen.findByLabelText('Bezeichnung'), 'x');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(await screen.findByRole('alert')).toHaveTextContent('Andy konnte die Änderungen nicht annehmen');
    expect(router.state.location.pathname).toBe('/finance/contracts/new');
  });

  it('that a conflict on a new contract should result into a notice that can be dismissed by reloading', async () => {
    // given
    const fakes = fakeRootStore(undefined, { contract: CONTRACT });
    fakes.andyContract.POST.mockResolvedValueOnce(failure(409));
    await renderApp('/finance/contracts/new', { rootStore: fakes.rootStore });
    await userEvent.type(await screen.findByLabelText('Bezeichnung'), 'x');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // when
    await userEvent.click(await screen.findByRole('button', { name: 'Neu laden' }));

    // then
    expect(screen.queryByRole('alert')).toBeNull();
  });
});
