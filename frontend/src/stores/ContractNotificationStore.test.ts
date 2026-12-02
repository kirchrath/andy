import { describe, expect, it, vi } from 'vitest';

import type { ContractDto } from '../api';
import { readPreference, STORAGE_KEYS, writePreference } from '../services';
import { fakeAndyContractClient, fakeNotifier, fakePushConnector, CONTRACT } from '../test';
import { LifeAreaStore } from './LifeAreaStore';
import { NotificationSettingsStore } from './NotificationSettingsStore';
import { ContractNotificationStore } from './ContractNotificationStore';

function contractWith(data: Partial<ContractDto['data']>, version = 0): ContractDto {
  return { data: { ...CONTRACT.data, ...data }, audit: { ...CONTRACT.audit, version } };
}

function createStore(contract: ContractDto | null = CONTRACT, active = true) {
  if (active) {
    writePreference(STORAGE_KEYS.alertNotifications, 'true');
  }
  const andyContract = fakeAndyContractClient(undefined, contract);
  const push = fakePushConnector();
  const lifeAreaStore = new LifeAreaStore();
  const notifier = fakeNotifier('granted');
  const settings = new NotificationSettingsStore(notifier.notifier);
  const translate = (key: string, options?: Record<string, unknown>) => `${key}:${JSON.stringify(options ?? {})}`;
  const store = new ContractNotificationStore(
    andyContract.client,
    push.connect,
    lifeAreaStore,
    notifier.notifier,
    settings,
    translate,
  );
  return { store, andyContract, push, lifeAreaStore, notifier, settings };
}

describe('ContractNotificationStore', () => {
  it('that a new open contract should result into a notification that opens the contract when it is clicked', async () => {
    // given
    const { store, push, andyContract, notifier } = createStore(
      contractWith({
        counterparty: 'Telekom',
        description: 'Customer 4711',
        cancellationDeadline: '2026-12-01T10:00:00Z',
      }),
    );
    const onOpen = vi.fn();
    store.start(onOpen);
    store.start(onOpen);

    // when
    push.handlers[0]?.onSignal({ id: 'contract-1' });
    push.handlers[0]?.onConnected();
    push.handlers[0]?.onDisconnected();

    // then
    await vi.waitFor(() => {
      expect(notifier.show).toHaveBeenCalledOnce();
    });
    expect(push.connect).toHaveBeenCalledTimes(1);
    expect(andyContract.GET).toHaveBeenCalledWith('/contracts/{id}', { params: { path: { id: 'contract-1' } } });
    const [content, onClick] = notifier.show.mock.calls[0] as [
      { title: string; body: string; tag: string },
      () => void,
    ];
    expect(content.title).toMatch(/^notifications\.contractTitle:\{"counterparty":"Telekom"/);
    expect(content.body).toMatch(/^notifications\.contractDeadline:\{"date":".+"\} · Customer 4711$/);
    expect(content.tag).toBe('contract-1');
    onClick();
    expect(onOpen).toHaveBeenCalledWith('contract-1');
  });

  it('that a contract without description and deadline should result into an empty text and a long one into a cut text', async () => {
    // given
    const bare = Object.fromEntries(
      Object.entries(CONTRACT.data).filter(([key]) => key !== 'description' && key !== 'cancellationDeadline'),
    ) as ContractDto['data'];
    const plain = createStore({ data: bare, audit: { ...CONTRACT.audit, version: 0 } });
    const longer = createStore(contractWith({ description: 'x'.repeat(200) }));
    plain.store.start(vi.fn());
    longer.store.start(vi.fn());

    // when
    plain.push.handlers[0]?.onSignal({ id: 'contract-1' });
    longer.push.handlers[0]?.onSignal({ id: 'contract-1' });

    // then
    await vi.waitFor(() => {
      expect(plain.notifier.show).toHaveBeenCalledOnce();
      expect(longer.notifier.show).toHaveBeenCalledOnce();
    });
    expect((plain.notifier.show.mock.calls[0] as [{ body: string }])[0].body).toBe('');
    expect((longer.notifier.show.mock.calls[0] as [{ body: string }])[0].body).toMatch(/…$/);
  });

  it.each([
    ['a changed contract', contractWith({}, 1)],
    ['an ended contract', contractWith({ status: 'ENDED' })],
    ['a contract of a hidden area', contractWith({ area: 'WORK' })],
  ])('that %s should result into no notification', async (_name, contract) => {
    // given
    const { store, push, andyContract, notifier, lifeAreaStore } = createStore(contract);
    lifeAreaStore.changeVisibility('WORK', false);
    store.start(vi.fn());

    // when
    push.handlers[0]?.onSignal({ id: 'contract-1' });

    // then
    await vi.waitFor(() => {
      expect(andyContract.GET).toHaveBeenCalledOnce();
    });
    expect(notifier.show).not.toHaveBeenCalled();
  });

  it('that inactive notifications should result into no request and no notification', () => {
    // given
    const { store, push, andyContract, notifier } = createStore(CONTRACT, false);
    store.start(vi.fn());

    // when
    push.handlers[0]?.onSignal({ id: 'contract-1' });

    // then
    expect(readPreference(STORAGE_KEYS.alertNotifications)).toBeNull();
    expect(push.connect).not.toHaveBeenCalled();
    expect(andyContract.GET).not.toHaveBeenCalled();
    expect(notifier.show).not.toHaveBeenCalled();
  });

  it('that switching the notifications on and off should result into connecting and closing', async () => {
    // given
    const { store, push, settings } = createStore(CONTRACT, false);
    store.start(vi.fn());

    // when
    await settings.enable();

    // then
    expect(push.connect).toHaveBeenCalledOnce();

    // when
    settings.disable();

    // then
    await vi.waitFor(() => {
      expect(push.close).toHaveBeenCalledOnce();
    });
  });

  it('that an unknown contract or an unreachable backend should result into no notification', async () => {
    // given
    const missing = createStore(null);
    missing.store.start(vi.fn());
    const failing = createStore();
    failing.andyContract.GET.mockRejectedValueOnce(new Error('network down'));
    failing.store.start(vi.fn());

    // when
    missing.push.handlers[0]?.onSignal({ id: 'contract-1' });
    failing.push.handlers[0]?.onSignal({ id: 'contract-1' });

    // then
    await vi.waitFor(() => {
      expect(missing.andyContract.GET).toHaveBeenCalledOnce();
      expect(failing.andyContract.GET).toHaveBeenCalledOnce();
    });
    expect(missing.notifier.show).not.toHaveBeenCalled();
    expect(failing.notifier.show).not.toHaveBeenCalled();
  });

  it('that stopping should close the connection and starting again should connect again', async () => {
    // given
    const { store, push } = createStore();
    store.start(vi.fn());

    // when
    await store.stop();
    await store.stop();
    store.start(vi.fn());

    // then
    expect(push.close).toHaveBeenCalledOnce();
    expect(push.connect).toHaveBeenCalledTimes(2);
  });
});
