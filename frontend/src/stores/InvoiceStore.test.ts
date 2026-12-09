import { describe, expect, it } from 'vitest';

import { INVOICE, fakeAndyInvoiceClient } from '../test';
import { InvoiceStore } from './InvoiceStore';

function createStore(invoice: typeof INVOICE | null = INVOICE) {
  const andyInvoice = fakeAndyInvoiceClient(undefined, invoice);
  return { store: new InvoiceStore(andyInvoice.client), andyInvoice };
}

function status(code: number) {
  return { data: undefined, error: undefined, response: new Response(null, { status: code }) } as never;
}

describe('InvoiceStore', () => {
  it('that loading should result into the invoice', async () => {
    // given
    const { store, andyInvoice } = createStore();

    // when
    await store.load('invoice-1');

    // then
    expect(andyInvoice.GET).toHaveBeenCalledWith('/invoices/{id}', { params: { path: { id: 'invoice-1' } } });
    expect(store.invoice).toEqual(INVOICE);
    expect(store.loadState).toBe('loaded');
  });

  it('that a missing, failing or unreachable invoice should result into the matching load state', async () => {
    // given
    const missing = createStore(null);

    // when
    await missing.store.load('x');

    // then
    expect(missing.store.loadState).toBe('notFound');
    expect(missing.store.invoice).toBeNull();

    // given
    const { store, andyInvoice } = createStore();
    andyInvoice.GET.mockResolvedValueOnce(status(500));

    // when
    await store.load('invoice-1');

    // then
    expect(store.loadState).toBe('failed');

    // given
    andyInvoice.GET.mockRejectedValueOnce(new Error('offline'));

    // when
    await store.reload();

    // then
    expect(store.loadState).toBe('failed');
  });

  it('that reloading without a invoice should do nothing', async () => {
    // given
    const { store, andyInvoice } = createStore();

    // when
    await store.reload();

    // then
    expect(andyInvoice.GET).not.toHaveBeenCalled();
  });

  it('that a late answer for a previous invoice should result into the latest invoice only', async () => {
    // given
    const { store, andyInvoice } = createStore();
    let resolveFirst: (value: unknown) => void = () => undefined;
    andyInvoice.GET.mockReturnValueOnce(new Promise((resolve) => (resolveFirst = resolve)) as never);
    let rejectSecond: (reason: Error) => void = () => undefined;
    andyInvoice.GET.mockReturnValueOnce(new Promise((_, reject) => (rejectSecond = reject)) as never);

    // when
    const first = store.load('first');
    const second = store.load('second');
    await store.load('third');
    resolveFirst({ data: undefined, error: undefined, response: new Response(null, { status: 500 }) });
    rejectSecond(new Error('late'));
    await Promise.all([first, second]);

    // then
    expect(store.loadState).toBe('loaded');
    expect(store.id).toBe('third');
  });

  it('that saving should result into a request with the loaded version and the new state', async () => {
    // given
    const { store, andyInvoice } = createStore();
    await store.load('invoice-1');
    const changed = { ...INVOICE, audit: { ...INVOICE.audit, version: 3 } };
    andyInvoice.PUT.mockResolvedValueOnce({ data: changed, error: undefined, response: new Response() });

    // when
    const saved = await store.save({ sender: 'Power company 2' });

    // then
    expect(saved).toBe(true);
    expect(andyInvoice.PUT).toHaveBeenCalledWith('/invoices/{id}', {
      params: { path: { id: 'invoice-1' } },
      body: { content: { sender: 'Power company 2' }, version: 2 },
    });
    expect(store.invoice).toEqual(changed);
    expect(store.saving).toBe(false);
  });

  it('that a refused or unreachable change should result into the matching error', async () => {
    // given
    const { store, andyInvoice } = createStore();
    await store.load('invoice-1');

    for (const [code, error] of [
      [409, 'conflict'],
      [400, 'invalid'],
      [500, 'failed'],
    ] as const) {
      // given
      andyInvoice.PUT.mockResolvedValueOnce(status(code));

      // when / then
      expect(await store.save({ sender: 'x' })).toBe(false);
      expect(store.saveError).toBe(error);
    }

    // given
    andyInvoice.POST.mockRejectedValueOnce(new Error('offline'));

    // when / then
    expect(await store.pay()).toBe(false);
    expect(store.saveError).toBe('failed');
  });

  it('that paying, reopening and cancelling should result into the matching requests', async () => {
    // given
    const { store, andyInvoice } = createStore();
    await store.load('invoice-1');

    // when
    await store.pay();
    await store.reopen();
    await store.cancel();

    // then
    for (const [index, action] of ['pay', 'reopen', 'cancel'].entries()) {
      expect(andyInvoice.POST).toHaveBeenNthCalledWith(index + 1, `/invoices/{id}/${action}`, {
        params: { path: { id: 'invoice-1' } },
      });
    }
  });

  it('that changes without a loaded invoice should result into nothing', async () => {
    // given
    const { store, andyInvoice } = createStore();

    // when / then
    expect(await store.save({ sender: 'x' })).toBe(false);
    expect(await store.pay()).toBe(false);
    expect(await store.remove()).toBe(false);
    expect(andyInvoice.PUT).not.toHaveBeenCalled();
  });

  it('that deleting should result into a request and a failing one into an error', async () => {
    // given
    const { store, andyInvoice } = createStore();
    await store.load('invoice-1');

    // when / then
    expect(await store.remove()).toBe(true);
    expect(andyInvoice.DELETE).toHaveBeenCalledWith('/invoices/{id}', { params: { path: { id: 'invoice-1' } } });

    // given
    andyInvoice.DELETE.mockResolvedValueOnce(status(500));

    // when / then
    expect(await store.remove()).toBe(false);
    expect(store.saveError).toBe('failed');

    // given
    andyInvoice.DELETE.mockRejectedValueOnce(new Error('offline'));

    // when / then
    expect(await store.remove()).toBe(false);
    expect(store.saveError).toBe('failed');
  });

  it('that creating should result into the id of the new invoice and a refusal into an error', async () => {
    // given
    const { store, andyInvoice } = createStore();

    // when
    const id = await store.create({ sender: 'Power company' });

    // then
    expect(id).toBe('invoice-1');
    expect(andyInvoice.POST).toHaveBeenCalledWith('/invoices', { body: { sender: 'Power company' } });

    // given
    andyInvoice.POST.mockResolvedValueOnce(status(400));

    // when / then
    expect(await store.create({ sender: '' })).toBeNull();
    expect(store.saveError).toBe('invalid');

    // given
    andyInvoice.POST.mockRejectedValueOnce(new Error('offline'));

    // when / then
    expect(await store.create({ sender: 'x' })).toBeNull();
    expect(store.saveError).toBe('failed');
  });

  it('that clearing the error should result into no error', async () => {
    // given
    const { store, andyInvoice } = createStore();
    andyInvoice.POST.mockResolvedValueOnce(status(500));
    await store.create({ sender: 'x' });

    // when
    store.clearError();

    // then
    expect(store.saveError).toBeNull();
  });
});
