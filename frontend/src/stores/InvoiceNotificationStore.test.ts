import { describe, expect, it, vi } from 'vitest';

import type { InvoiceDto } from '../api';
import { readPreference, STORAGE_KEYS, writePreference } from '../services';
import { fakeAndyInvoiceClient, fakeNotifier, fakePushConnector, INVOICE } from '../test';
import { LifeAreaStore } from './LifeAreaStore';
import { NotificationSettingsStore } from './NotificationSettingsStore';
import { InvoiceNotificationStore } from './InvoiceNotificationStore';

function invoiceWith(data: Partial<InvoiceDto['data']>, version = 0): InvoiceDto {
  return { data: { ...INVOICE.data, ...data }, audit: { ...INVOICE.audit, version } };
}

function createStore(invoice: InvoiceDto | null = INVOICE, active = true) {
  if (active) {
    writePreference(STORAGE_KEYS.alertNotifications, 'true');
  }
  const andyInvoice = fakeAndyInvoiceClient(undefined, invoice);
  const push = fakePushConnector();
  const lifeAreaStore = new LifeAreaStore();
  const notifier = fakeNotifier('granted');
  const settings = new NotificationSettingsStore(notifier.notifier);
  const translate = (key: string, options?: Record<string, unknown>) => `${key}:${JSON.stringify(options ?? {})}`;
  const store = new InvoiceNotificationStore(
    andyInvoice.client,
    push.connect,
    lifeAreaStore,
    notifier.notifier,
    settings,
    translate,
  );
  return { store, andyInvoice, push, lifeAreaStore, notifier, settings };
}

describe('InvoiceNotificationStore', () => {
  it('that a new open invoice should result into a notification that opens the invoice when it is clicked', async () => {
    // given
    const { store, push, andyInvoice, notifier } = createStore(
      invoiceWith({ issuer: 'Power Ltd', description: 'Customer 4711', dueDate: '2026-12-01T10:00:00Z' }),
    );
    const onOpen = vi.fn();
    store.start(onOpen);
    store.start(onOpen);

    // when
    push.handlers[0]?.onSignal({ id: 'invoice-1' });
    push.handlers[0]?.onConnected();
    push.handlers[0]?.onDisconnected();

    // then
    await vi.waitFor(() => {
      expect(notifier.show).toHaveBeenCalledOnce();
    });
    expect(push.connect).toHaveBeenCalledTimes(1);
    expect(andyInvoice.GET).toHaveBeenCalledWith('/invoices/{id}', { params: { path: { id: 'invoice-1' } } });
    const [content, onClick] = notifier.show.mock.calls[0] as [
      { title: string; body: string; tag: string },
      () => void,
    ];
    expect(content.title).toMatch(/^notifications\.invoiceTitle:\{"issuer":"Power Ltd"/);
    expect(content.body).toMatch(/^notifications\.invoiceDue:\{"date":".+"\} · Customer 4711$/);
    expect(content.tag).toBe('invoice-1');
    onClick();
    expect(onOpen).toHaveBeenCalledWith('invoice-1');
  });

  it('that a invoice without description and due date should result into an empty text and a long one into a cut text', async () => {
    // given
    const bare = Object.fromEntries(
      Object.entries(INVOICE.data).filter(([key]) => key !== 'description' && key !== 'dueDate'),
    ) as InvoiceDto['data'];
    const plain = createStore({ data: bare, audit: { ...INVOICE.audit, version: 0 } });
    const longer = createStore(invoiceWith({ description: 'x'.repeat(200) }));
    plain.store.start(vi.fn());
    longer.store.start(vi.fn());

    // when
    plain.push.handlers[0]?.onSignal({ id: 'invoice-1' });
    longer.push.handlers[0]?.onSignal({ id: 'invoice-1' });

    // then
    await vi.waitFor(() => {
      expect(plain.notifier.show).toHaveBeenCalledOnce();
      expect(longer.notifier.show).toHaveBeenCalledOnce();
    });
    expect((plain.notifier.show.mock.calls[0] as [{ body: string }])[0].body).toBe('');
    expect((longer.notifier.show.mock.calls[0] as [{ body: string }])[0].body).toMatch(/…$/);
  });

  it.each([
    ['a changed invoice', invoiceWith({}, 1)],
    ['a done invoice', invoiceWith({ status: 'PAID' })],
    ['a invoice of a hidden area', invoiceWith({ area: 'WORK' })],
  ])('that %s should result into no notification', async (_name, invoice) => {
    // given
    const { store, push, andyInvoice, notifier, lifeAreaStore } = createStore(invoice);
    lifeAreaStore.changeVisibility('WORK', false);
    store.start(vi.fn());

    // when
    push.handlers[0]?.onSignal({ id: 'invoice-1' });

    // then
    await vi.waitFor(() => {
      expect(andyInvoice.GET).toHaveBeenCalledOnce();
    });
    expect(notifier.show).not.toHaveBeenCalled();
  });

  it('that inactive notifications should result into no request and no notification', () => {
    // given
    const { store, push, andyInvoice, notifier } = createStore(INVOICE, false);
    store.start(vi.fn());

    // when
    push.handlers[0]?.onSignal({ id: 'invoice-1' });

    // then
    expect(readPreference(STORAGE_KEYS.alertNotifications)).toBeNull();
    expect(push.connect).not.toHaveBeenCalled();
    expect(andyInvoice.GET).not.toHaveBeenCalled();
    expect(notifier.show).not.toHaveBeenCalled();
  });

  it('that switching the notifications on and off should result into connecting and closing', async () => {
    // given
    const { store, push, settings } = createStore(INVOICE, false);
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

  it('that an unknown invoice or an unreachable backend should result into no notification', async () => {
    // given
    const missing = createStore(null);
    missing.store.start(vi.fn());
    const failing = createStore();
    failing.andyInvoice.GET.mockRejectedValueOnce(new Error('network down'));
    failing.store.start(vi.fn());

    // when
    missing.push.handlers[0]?.onSignal({ id: 'invoice-1' });
    failing.push.handlers[0]?.onSignal({ id: 'invoice-1' });

    // then
    await vi.waitFor(() => {
      expect(missing.andyInvoice.GET).toHaveBeenCalledOnce();
      expect(failing.andyInvoice.GET).toHaveBeenCalledOnce();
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
