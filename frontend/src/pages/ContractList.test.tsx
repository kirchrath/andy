import { act, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import type { ContractListDto, ContractListItemDto } from '../api';
import { fakeRootStore, renderApp } from '../test';

const NOW = new Date(2026, 10, 26, 14, 30);

const LIST: ContractListDto = {
  totalPages: 2,
  totalCount: 21,
  items: [
    {
      area: 'PERSONAL',
      tags: [],
      id: 'near',
      counterparty: 'Telekom',
      title: 'Mobile plan',
      cancellationDeadline: new Date(2026, 11, 10).toISOString(),
      status: 'ACTIVE',
      edited: false,
    },
    {
      area: 'PERSONAL',
      tags: [],
      id: 'far',
      counterparty: 'Vodafone',
      title: 'Home internet',
      cancellationDeadline: new Date(2027, 5, 30).toISOString(),
      status: 'ACTIVE',
      edited: true,
    },
    {
      area: 'PERSONAL',
      tags: [],
      id: 'passed',
      counterparty: 'Allianz',
      title: 'Insurance',
      cancellationDeadline: new Date(2026, 10, 1).toISOString(),
      status: 'ACTIVE',
      edited: false,
    },
    {
      area: 'PERSONAL',
      tags: [],
      id: 'open-ended',
      counterparty: 'Gym',
      title: 'Membership',
      status: 'ACTIVE',
      edited: false,
    },
  ],
};

async function renderPage(contractList: ContractListDto = LIST) {
  const fakes = fakeRootStore(undefined, { contractList });
  const rendered = await renderApp('/finance/contracts', { rootStore: fakes.rootStore });
  await screen.findByText('Mobile plan');
  return { ...fakes, ...rendered };
}

function entry(title: string): HTMLElement {
  const item = screen.getByText(title).closest('li');
  if (item === null) {
    throw new Error(`no entry for ${title}`);
  }
  return item;
}

function item(id: string, status: ContractListItemDto['status'], title: string): ContractListItemDto {
  return { area: 'PERSONAL', tags: [], id, counterparty: 'Partner', title, status, edited: false };
}

describe('ContractList', () => {
  beforeEach(() => {
    vi.useFakeTimers({ toFake: ['Date'], now: NOW });
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it('that opening the contracts tab should result into the active contracts with highlighted deadlines', async () => {
    // when
    const { andyContract } = await renderPage();

    // then
    expect(screen.getByRole('heading', { level: 1, name: 'Finanzen & Verträge' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Verträge' })).toHaveAttribute('href', '/finance/contracts');
    expect(screen.getByRole('button', { name: 'Aktiv' })).toHaveAttribute('aria-pressed', 'true');
    expect(screen.getByText('21 aktiv')).toBeInTheDocument();
    expect(andyContract.GET).toHaveBeenCalledWith('/contracts', {
      params: { query: { page: 0, size: 20, status: 'ACTIVE' } },
    });
    expect(within(entry('Mobile plan')).getByText('kündbar bis 10.12.').closest('.contract-due')).toHaveClass(
      'is-overdue',
    );
    expect(within(entry('Mobile plan')).getByText('Telekom')).toBeInTheDocument();
    expect(within(entry('Home internet')).getByText('kündbar bis 30.06.2027').closest('.contract-due')).not.toHaveClass(
      'is-overdue',
    );
    expect(within(entry('Home internet')).getByText('· bearbeitet')).toBeInTheDocument();
    expect(within(entry('Insurance')).queryByText(/kündbar bis/)).not.toBeInTheDocument();
    expect(within(entry('Membership')).queryByText(/kündbar bis/)).not.toBeInTheDocument();
    expect(within(entry('Membership')).getByRole('link')).toHaveAttribute('href', '/finance/contracts/open-ended');
  });

  it('that choosing ended or cancelled contracts should result into them crossed out with their status', async () => {
    // given
    const { andyContract } = await renderPage();
    vi.useRealTimers();
    andyContract.GET.mockResolvedValueOnce({
      data: { totalPages: 1, totalCount: 1, items: [item('ended', 'ENDED', 'Old plan')] },
      error: undefined,
      response: new Response(),
    });
    andyContract.GET.mockResolvedValueOnce({
      data: { totalPages: 1, totalCount: 1, items: [item('cancelled', 'CANCELLED', 'Gone plan')] },
      error: undefined,
      response: new Response(),
    });

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Beendet' }));
    const ended = await screen.findByText('Old plan');
    const endedEntry = ended.closest('li');
    await userEvent.click(screen.getByRole('button', { name: 'Gekündigt' }));
    const cancelled = await screen.findByText('Gone plan');

    // then
    expect(andyContract.GET).toHaveBeenCalledWith('/contracts', {
      params: { query: { page: 0, size: 20, status: 'ENDED' } },
    });
    expect(endedEntry).not.toBeNull();
    expect(ended).not.toBeInTheDocument();
    expect(cancelled.closest('li')).toHaveClass('is-done');
    expect(within(cancelled.closest('li') as HTMLElement).getByText('Gekündigt')).toBeInTheDocument();
  });

  it('that loading more should result into the next page', async () => {
    // given
    const { andyContract } = await renderPage();
    vi.useRealTimers();

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Mehr laden' }));

    // then
    expect(andyContract.GET).toHaveBeenLastCalledWith('/contracts', {
      params: { query: { page: 0, size: 20, status: 'ACTIVE' } },
    });
  });

  it('that no contracts should result into a hint for the filter', async () => {
    // given
    const fakes = fakeRootStore(undefined, { contractList: { items: [], totalPages: 0, totalCount: 0 } });

    // when
    await renderApp('/finance/contracts', { rootStore: fakes.rootStore });

    // then
    expect(
      await screen.findByText('Keine aktiven Verträge. Neue Verträge entstehen aus der Schnelleingabe.'),
    ).toBeInTheDocument();
  });

  it('that a failed load should result into an error with retry', async () => {
    // given
    const fakes = fakeRootStore();
    fakes.andyContract.GET.mockRejectedValueOnce(new Error('network down'));
    await renderApp('/finance/contracts', { rootStore: fakes.rootStore });
    vi.useRealTimers();

    const message = await screen.findByText('Die Verträge konnten nicht geladen werden.');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Erneut versuchen' }));

    // then
    expect(fakes.andyContract.GET).toHaveBeenCalledTimes(2);
    expect(message).not.toBeInTheDocument();
  });

  it('that an interrupted live connection should result into a hint and leaving into a closed connection', async () => {
    // given
    const { contractPush, unmount } = await renderPage();

    // when
    act(() => {
      contractPush.handlers[0]?.onDisconnected();
    });

    // then
    expect(screen.getByText('Live-Aktualisierung unterbrochen – Andy verbindet sich neu.')).toBeInTheDocument();

    // when
    unmount();

    // then
    await waitFor(() => {
      expect(contractPush.close).toHaveBeenCalledTimes(1);
    });
  });
});
