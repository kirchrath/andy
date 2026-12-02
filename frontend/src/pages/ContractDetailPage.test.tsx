import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';

import type { ContractDto } from '../api';
import { fakeRootStore, CONTRACT, renderApp } from '../test';

type ContractResponse = Awaited<ReturnType<ReturnType<typeof fakeRootStore>['andyContract']['PUT']>>;

const START = new Date(2026, 0, 1);
const END = new Date(2027, 11, 31);
const DEADLINE = new Date(2027, 8, 30);
const LOADED: ContractDto = {
  ...CONTRACT,
  data: {
    ...CONTRACT.data,
    startDate: START.toISOString(),
    endDate: END.toISOString(),
    cancellationDeadline: DEADLINE.toISOString(),
  },
};
const PATH = '/finance/contracts/contract-1';

function response(contract: ContractDto | undefined, status = 200): ContractResponse {
  return { data: contract, error: undefined, response: new Response(null, { status }) };
}

async function renderPage(contract: ContractDto | null = LOADED) {
  const fakes = fakeRootStore(undefined, { contract });
  const rendered = await renderApp(PATH, { rootStore: fakes.rootStore });
  return { ...fakes, ...rendered };
}

async function renderLoaded(contract: ContractDto = LOADED) {
  const rendered = await renderPage(contract);
  await screen.findByRole('heading', { level: 1, name: new RegExp(contract.data.title) });
  return rendered;
}

describe('ContractDetailPage', () => {
  it('that opening a contract should result into its data, status and origin', async () => {
    // when
    const { andyContract } = await renderLoaded();

    // then
    expect(andyContract.GET).toHaveBeenCalledWith('/contracts/{id}', { params: { path: { id: 'contract-1' } } });
    expect(screen.getByText('Finanzen & Verträge', { selector: '.contract-back span' }).closest('a')).toHaveAttribute(
      'href',
      '/finance',
    );
    expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('Mobile plan · Telekom');
    expect(screen.getByText('Aktiv', { selector: '.tag' })).toBeInTheDocument();
    expect(screen.getByText(/Version 3/)).toBeInTheDocument();
    expect(screen.getByLabelText('Vertragspartner')).toHaveValue('Telekom');
    expect(screen.getByLabelText('Bezeichnung')).toHaveValue('Mobile plan');
    expect(screen.getByLabelText('Beschreibung')).toHaveValue('Two years');
    expect(screen.getByLabelText('Beginn')).toHaveValue('2026-01-01');
    expect(screen.getByLabelText('Ende')).toHaveValue('2027-12-31');
    expect(screen.getByLabelText('Kündigungsfrist bis')).toHaveValue('2027-09-30');
    expect(screen.getByText('Von Andy aus einer Eingabe erkannt')).toBeInTheDocument();
    expect(screen.getByText('Bereich: Privat')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Beenden' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Kündigen' })).toBeInTheDocument();
  });

  it('that saving changes should result into an update with the loaded version', async () => {
    // given
    const { andyContract } = await renderLoaded();
    const saved: ContractDto = {
      data: { ...LOADED.data, counterparty: 'Vodafone', title: 'Home internet', edited: true },
      audit: { ...LOADED.audit, version: 4 },
    };
    andyContract.PUT.mockResolvedValueOnce(response(saved));

    // when
    await userEvent.clear(screen.getByLabelText('Vertragspartner'));
    await userEvent.type(screen.getByLabelText('Vertragspartner'), '  Vodafone ');
    await userEvent.clear(screen.getByLabelText('Bezeichnung'));
    await userEvent.type(screen.getByLabelText('Bezeichnung'), 'Home internet');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(andyContract.PUT).toHaveBeenCalledWith('/contracts/{id}', {
      params: { path: { id: 'contract-1' } },
      body: {
        counterparty: 'Vodafone',
        title: 'Home internet',
        description: 'Two years',
        startDate: START.toISOString(),
        endDate: END.toISOString(),
        cancellationDeadline: DEADLINE.toISOString(),
        tags: [],
        version: 3,
      },
    });
    expect(await screen.findByRole('heading', { level: 1, name: /Vodafone/ })).toBeInTheDocument();
    expect(
      screen.getByText('Bearbeitet: Neue Analyse-Ergebnisse überschreiben deine Änderungen nicht mehr.'),
    ).toBeInTheDocument();
  });

  it('that removing description and dates should result into an update without them', async () => {
    // given
    const { andyContract } = await renderLoaded();

    // when
    await userEvent.clear(screen.getByLabelText('Beschreibung'));
    await userEvent.clear(screen.getByLabelText('Beginn'));
    await userEvent.clear(screen.getByLabelText('Ende'));
    await userEvent.clear(screen.getByLabelText('Kündigungsfrist bis'));
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(andyContract.PUT).toHaveBeenCalledWith('/contracts/{id}', {
      params: { path: { id: 'contract-1' } },
      body: { counterparty: 'Telekom', title: 'Mobile plan', tags: [], version: 3 },
    });
  });

  it('that a contract without optional fields should result into empty fields that discarding restores', async () => {
    // given
    const bare = { ...LOADED.data };
    delete bare.description;
    delete bare.startDate;
    delete bare.endDate;
    delete bare.cancellationDeadline;
    await renderLoaded({ ...LOADED, data: bare });

    // then
    expect(screen.getByLabelText('Beginn')).toHaveValue('');
    expect(screen.getByLabelText('Kündigungsfrist bis')).toHaveValue('');

    // when
    await userEvent.type(screen.getByLabelText('Kündigungsfrist bis'), '2026-12-05');
    await userEvent.type(screen.getByLabelText('Beschreibung'), 'Note');
    await userEvent.click(screen.getByRole('button', { name: 'Verwerfen' }));

    // then
    expect(screen.getByLabelText('Kündigungsfrist bis')).toHaveValue('');
    expect(screen.getByLabelText('Beschreibung')).toHaveValue('');
  });

  it('that a contract of a project should keep the project when it is saved', async () => {
    // given
    const { andyContract } = await renderLoaded({ ...LOADED, data: { ...LOADED.data, projectId: 'move' } });

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(andyContract.PUT).toHaveBeenCalledWith(
      '/contracts/{id}',
      expect.objectContaining({ body: expect.objectContaining({ projectId: 'move' }) as unknown }),
    );
  });

  it.each([
    ['without a counterparty', 'Vertragspartner', 'Bitte gib den Vertragspartner ein.'],
    ['without a title', 'Bezeichnung', 'Bitte gib eine Bezeichnung ein.'],
  ])('that saving %s should result into a hint and no update', async (_name, label, hint) => {
    // given
    const { andyContract } = await renderLoaded();
    await userEvent.clear(screen.getByLabelText(label));

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(await screen.findByText(hint)).toBeInTheDocument();
    expect(andyContract.PUT).not.toHaveBeenCalled();
  });

  it('that typing after a hint should remove the hint and discarding should restore the stored values', async () => {
    // given
    await renderLoaded();
    await userEvent.clear(screen.getByLabelText('Vertragspartner'));
    await userEvent.clear(screen.getByLabelText('Bezeichnung'));
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));
    await screen.findByText('Bitte gib den Vertragspartner ein.');
    await screen.findByText('Bitte gib eine Bezeichnung ein.');

    // when
    await userEvent.type(screen.getByLabelText('Vertragspartner'), 'X');
    await userEvent.type(screen.getByLabelText('Bezeichnung'), 'Y');

    // then
    expect(screen.queryByText('Bitte gib den Vertragspartner ein.')).toBeNull();
    expect(screen.queryByText('Bitte gib eine Bezeichnung ein.')).toBeNull();

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Verwerfen' }));

    // then
    expect(screen.getByLabelText('Vertragspartner')).toHaveValue('Telekom');
    expect(screen.getByLabelText('Bezeichnung')).toHaveValue('Mobile plan');
  });

  it('that a conflict should result into a hint that reloads the current version', async () => {
    // given
    const { andyContract } = await renderLoaded();
    andyContract.PUT.mockResolvedValueOnce(response(undefined, 409));
    await userEvent.type(screen.getByLabelText('Bezeichnung'), ' now');
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));
    await screen.findByText('Der Vertrag wurde inzwischen geändert.');
    andyContract.GET.mockResolvedValueOnce(
      response({
        ...LOADED,
        data: { ...LOADED.data, title: 'Changed elsewhere' },
        audit: { ...LOADED.audit, version: 5 },
      }),
    );

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Neu laden' }));

    // then
    expect(await screen.findByRole('heading', { level: 1, name: /Changed elsewhere/ })).toBeInTheDocument();
    expect(screen.getByLabelText('Bezeichnung')).toHaveValue('Changed elsewhere');
    expect(screen.queryByText('Der Vertrag wurde inzwischen geändert.')).toBeNull();
  });

  it.each([
    [400, 'Andy konnte die Änderungen nicht annehmen. Prüfe die Eingaben und versuche es erneut.'],
    [500, 'Speichern fehlgeschlagen. Deine Eingaben bleiben erhalten – versuche es gleich noch einmal.'],
  ])('that a status %i while saving should result into an error and kept input', async (status, message) => {
    // given
    const { andyContract } = await renderLoaded();
    andyContract.PUT.mockResolvedValueOnce(response(undefined, status));
    await userEvent.type(screen.getByLabelText('Bezeichnung'), ' now');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Speichern' }));

    // then
    expect(await screen.findByText(message)).toBeInTheDocument();
    expect(screen.getByLabelText('Bezeichnung')).toHaveValue('Mobile plan now');
  });

  it('that ending should result into an ended contract that can be reactivated', async () => {
    // given
    const { andyContract } = await renderLoaded();
    const ended: ContractDto = {
      data: { ...LOADED.data, status: 'ENDED', edited: true },
      audit: { ...LOADED.audit, version: 4 },
    };
    andyContract.POST.mockResolvedValueOnce(response(ended));

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Beenden' }));

    // then
    expect(andyContract.POST).toHaveBeenCalledWith('/contracts/{id}/end', { params: { path: { id: 'contract-1' } } });
    expect(await screen.findByRole('button', { name: 'Wieder aktivieren' })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Kündigen' })).toBeNull();
    expect(screen.getByText('Beendet', { selector: '.tag' })).toBeInTheDocument();

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Wieder aktivieren' }));

    // then
    expect(andyContract.POST).toHaveBeenLastCalledWith('/contracts/{id}/reactivate', {
      params: { path: { id: 'contract-1' } },
    });
  });

  it('that cancelling should result into a cancelled contract with its date', async () => {
    // given
    const { andyContract } = await renderLoaded();
    const cancelled: ContractDto = {
      data: { ...LOADED.data, status: 'CANCELLED', cancelledDate: '2026-11-26T14:00:00Z', edited: true },
      audit: { ...LOADED.audit, version: 4 },
    };
    andyContract.POST.mockResolvedValueOnce(response(cancelled));

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Kündigen' }));

    // then
    expect(andyContract.POST).toHaveBeenCalledWith('/contracts/{id}/cancel', {
      params: { path: { id: 'contract-1' } },
    });
    expect(await screen.findByRole('button', { name: 'Wieder aktivieren' })).toBeInTheDocument();
    expect(screen.getByText('Gekündigt', { selector: '.tag' })).toBeInTheDocument();
    expect(screen.getByText(/gekündigt 26\.11\.2026/)).toBeInTheDocument();
  });

  it('that a failed status change should result into an error', async () => {
    // given
    const { andyContract } = await renderLoaded();
    andyContract.POST.mockResolvedValueOnce(response(undefined, 500));

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Beenden' }));

    // then
    expect(
      await screen.findByText('Der Status konnte nicht geändert werden. Versuche es gleich noch einmal.'),
    ).toBeInTheDocument();
  });

  it('that an unknown contract should result into a not found hint', async () => {
    // when
    await renderPage(null);

    // then
    expect(await screen.findByRole('heading', { name: 'Vertrag nicht gefunden' })).toBeInTheDocument();
  });

  it('that a failed load should result into an error with retry', async () => {
    // given
    const fakes = fakeRootStore();
    fakes.andyContract.GET.mockRejectedValueOnce(new Error('network down'));
    await renderApp(PATH, { rootStore: fakes.rootStore });
    const alert = await screen.findByRole('alert');
    const message = within(alert).getByText('Der Vertrag konnte nicht geladen werden.');

    // when
    await userEvent.click(within(alert).getByRole('button', { name: 'Erneut versuchen' }));

    // then
    expect(await screen.findByRole('heading', { level: 1, name: /Mobile plan/ })).toBeInTheDocument();
    expect(message).not.toBeInTheDocument();
  });

  it('that loading should result into a progress bar', async () => {
    // given
    const fakes = fakeRootStore();
    fakes.andyContract.GET.mockReturnValueOnce(new Promise(() => undefined));

    // when
    await renderApp(PATH, { rootStore: fakes.rootStore });

    // then
    expect(screen.getByRole('progressbar')).toBeInTheDocument();
  });

  it('that a contract from an email should result into the source with sender and subject', async () => {
    // given
    const contract = {
      ...CONTRACT,
      data: {
        ...CONTRACT.data,
        origin: { source: 'MAIL', from: 'Telekom <service@telekom.test>', subject: 'Your contract' },
      },
    } as const;
    const fakes = fakeRootStore(undefined, { contract });

    // when
    await renderApp(PATH, { rootStore: fakes.rootStore });

    // then
    expect(await screen.findByText('Aus einer E-Mail erkannt')).toBeInTheDocument();
    expect(screen.getByText('Von: Telekom <service@telekom.test>')).toBeInTheDocument();
    expect(screen.getByText('Betreff: Your contract')).toBeInTheDocument();
  });
});
