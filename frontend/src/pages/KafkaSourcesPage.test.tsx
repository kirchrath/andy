import { act, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import type { ClusterDto, ClusterListDto } from '../api';
import { CLUSTER, fakeRootStore, renderApp } from '../test';

const FAILED: ClusterDto = {
  ...CLUSTER,
  name: 'home',
  area: 'PERSONAL',
  status: 'FAILED',
  failures: 3,
  lastError: 'Connection refused',
};
const OFF: ClusterDto = { ...CLUSTER, name: 'old', enabled: false, status: 'FAILED', lastError: 'Old error' };
const LIST: ClusterListDto = { items: [CLUSTER, FAILED, OFF] };

async function renderPage(clusterList: ClusterListDto = LIST) {
  const fakes = fakeRootStore(undefined, { clusterList });
  const rendered = await renderApp('/kafka', { rootStore: fakes.rootStore });
  return { ...fakes, ...rendered };
}

describe('KafkaSourcesPage', () => {
  beforeEach(() => {
    vi.useFakeTimers({ toFake: ['setInterval', 'clearInterval'] });
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it('that opening the page should result into the clusters with their state', async () => {
    // when
    const { andyKafka } = await renderPage();

    // then
    expect(screen.getByRole('heading', { level: 1, name: 'Kafka-Quellen' })).toBeInTheDocument();
    expect(andyKafka.GET).toHaveBeenCalledWith('/clusters');
    const partner = (await screen.findByText('partner')).closest('li');
    expect(partner).not.toBeNull();
    expect(within(partner as HTMLElement).getByText('Server: kafka.partner.test:9092')).toBeInTheDocument();
    expect(within(partner as HTMLElement).getByText('Topics: .*dlt$')).toBeInTheDocument();
    expect(within(partner as HTMLElement).getByText('In Ordnung')).toBeInTheDocument();
    expect(within(partner as HTMLElement).getByRole('switch', { name: 'partner lesen' })).toHaveAttribute(
      'aria-checked',
      'true',
    );
    expect(within(partner as HTMLElement).getByRole('img', { name: 'Beruflich' })).toBeInTheDocument();
    const home = screen.getByText('home').closest('li') as HTMLElement;
    expect(within(home).getByText('Fehler')).toBeInTheDocument();
    expect(within(home).getByText('3 Fehler in Folge')).toBeInTheDocument();
    expect(within(home).getByText('Connection refused')).toBeInTheDocument();
    const off = screen.getByText('old').closest('li') as HTMLElement;
    expect(off).toHaveClass('is-archived');
    expect(within(off).getByRole('switch', { name: 'old lesen' })).toHaveAttribute('aria-checked', 'false');
    expect(within(off).queryByText('Fehler')).not.toBeInTheDocument();
    expect(within(off).queryByText('Old error')).not.toBeInTheDocument();
  });

  it('that switching a cluster should result into its new state', async () => {
    // given
    const { andyKafka } = await renderPage();
    const partner = (await screen.findByText('partner')).closest('li') as HTMLElement;

    // when
    await userEvent.click(within(partner).getByRole('switch', { name: 'partner lesen' }));

    // then
    expect(andyKafka.PUT).toHaveBeenCalledWith('/clusters/{name}/enabled', {
      params: { path: { name: 'partner' } },
      body: { enabled: false },
    });
    await waitFor(() => {
      expect(within(partner).getByRole('switch', { name: 'partner lesen' })).toHaveAttribute('aria-checked', 'false');
    });
  });

  it('that refreshing and the timer should result into a reload of the clusters', async () => {
    // given
    const { andyKafka } = await renderPage();
    await screen.findByText('partner');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Aktualisieren' }));
    await act(async () => {
      await vi.advanceTimersByTimeAsync(10_000);
    });

    // then
    expect(andyKafka.GET).toHaveBeenCalledTimes(3);
  });

  it('that no clusters should result into a hint', async () => {
    // when
    await renderPage({ items: [] });

    // then
    expect(await screen.findByText('Es sind keine Kafka-Cluster eingerichtet.')).toBeInTheDocument();
  });

  it('that a failed load and a failed switch should result into hints with retry', async () => {
    // given
    const fakes = fakeRootStore(undefined, { clusterList: LIST });
    fakes.andyKafka.GET.mockRejectedValueOnce(new Error('network down'));
    await renderApp('/kafka', { rootStore: fakes.rootStore });
    await screen.findByText('Die Kafka-Quellen konnten nicht geladen werden.');

    // when
    await userEvent.click(screen.getByRole('button', { name: 'Erneut versuchen' }));
    const partner = (await screen.findByText('partner')).closest('li') as HTMLElement;
    fakes.andyKafka.PUT.mockRejectedValueOnce(new Error('network down'));
    await userEvent.click(within(partner).getByRole('switch', { name: 'partner lesen' }));

    // then
    expect(
      await screen.findByText('Der Schalter konnte nicht umgelegt werden. Versuche es gleich noch einmal.'),
    ).toBeInTheDocument();
    expect(screen.queryByText('Die Kafka-Quellen konnten nicht geladen werden.')).not.toBeInTheDocument();
  });
});
