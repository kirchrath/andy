import { describe, expect, it } from 'vitest';

import type { InvoiceDto } from '../api';
import { fakeAndyInvoiceClient, INVOICE } from '../test';
import { InvoiceStore } from './InvoiceStore';

type InvoiceResponse = Awaited<ReturnType<ReturnType<typeof fakeAndyInvoiceClient>['PUT']>>;

const CHANGES = { issuer: 'Gas Ltd', amount: 10, currency: 'EUR' } as const;

function invoiceResponse(invoice: InvoiceDto): InvoiceResponse {
  return { data: invoice, error: undefined, response: new Response() };
}

function failedResponse(status: number): InvoiceResponse {
  return { data: undefined, error: undefined, response: new Response(null, { status }) };
}

function withVersion(version: number): InvoiceDto {
  return { ...INVOICE, audit: { ...INVOICE.audit, version } };
}

function createStore(andyInvoice = fakeAndyInvoiceClient()) {
  return { store: new InvoiceStore(andyInvoice.client), andyInvoice };
}

async function loadedStore(andyInvoice = fakeAndyInvoiceClient()) {
  const created = createStore(andyInvoice);
  await created.store.load('invoice-1');
  return created;
}

describe('InvoiceStore', () => {
  it('that loading a invoice should result into the loaded invoice', async () => {
    // given
    const { store, andyInvoice } = createStore();

    // when
    const loading = store.load('invoice-1');
    const stateWhileLoading = store.loadState;
    await loading;

    // then
    expect(stateWhileLoading).toBe('loading');
    expect(andyInvoice.GET).toHaveBeenCalledWith('/invoices/{id}', { params: { path: { id: 'invoice-1' } } });
    expect(store.id).toBe('invoice-1');
    expect(store.invoice).toEqual(INVOICE);
    expect(store.loadState).toBe('loaded');
  });

  it('that loading an unknown invoice should result into not found', async () => {
    // given
    const { store } = createStore(fakeAndyInvoiceClient(undefined, null));

    // when
    await store.load('unknown');

    // then
    expect(store.invoice).toBeNull();
    expect(store.loadState).toBe('notFound');
  });

  it('that a server error while loading should result into a failed load', async () => {
    // given
    const { store, andyInvoice } = createStore();
    andyInvoice.GET.mockResolvedValueOnce(failedResponse(500));

    // when
    await store.load('invoice-1');

    // then
    expect(store.loadState).toBe('failed');
  });

  it('that an unreachable backend while loading should result into a failed load', async () => {
    // given
    const { store, andyInvoice } = createStore();
    andyInvoice.GET.mockRejectedValueOnce(new Error('network down'));

    // when
    await store.load('invoice-1');

    // then
    expect(store.loadState).toBe('failed');
  });

  it('that loading another invoice should result into no invoice of the previous one meanwhile', async () => {
    // given
    const { store, andyInvoice } = await loadedStore();
    let resolveSecond: (response: InvoiceResponse) => void = () => undefined;
    andyInvoice.GET.mockReturnValueOnce(new Promise((resolve) => (resolveSecond = resolve)));

    // when
    const loading = store.load('invoice-2');
    const invoiceWhileLoading = store.invoice;
    resolveSecond(invoiceResponse(withVersion(7)));
    await loading;

    // then
    expect(invoiceWhileLoading).toBeNull();
    expect(store.invoice?.audit.version).toBe(7);
  });

  it('that a late answer for a previous invoice should result into the latest invoice only', async () => {
    // given
    const { store, andyInvoice } = createStore();
    let resolveFirst: (response: InvoiceResponse) => void = () => undefined;
    let rejectOther: (error: Error) => void = () => undefined;
    andyInvoice.GET.mockReturnValueOnce(new Promise((resolve) => (resolveFirst = resolve)))
      .mockReturnValueOnce(new Promise((_, reject) => (rejectOther = reject)))
      .mockResolvedValueOnce(invoiceResponse(withVersion(9)));
    const first = store.load('invoice-1');
    const other = store.load('invoice-2');
    await store.load('invoice-3');

    // when
    resolveFirst(invoiceResponse(withVersion(1)));
    rejectOther(new Error('network down'));
    await Promise.all([first, other]);

    // then
    expect(store.id).toBe('invoice-3');
    expect(store.invoice?.audit.version).toBe(9);
    expect(store.loadState).toBe('loaded');
  });

  it('that reloading should result into loading the current invoice again', async () => {
    // given
    const { store, andyInvoice } = await loadedStore();

    // when
    await store.reload();

    // then
    expect(andyInvoice.GET).toHaveBeenCalledTimes(2);
  });

  it('that reloading without invoice should result into no request', async () => {
    // given
    const { store, andyInvoice } = createStore();

    // when
    await store.reload();

    // then
    expect(andyInvoice.GET).not.toHaveBeenCalled();
  });

  it('that saving changes should result into an update with the loaded version', async () => {
    // given
    const { store, andyInvoice } = await loadedStore();
    andyInvoice.PUT.mockResolvedValueOnce(invoiceResponse(withVersion(4)));

    // when
    const saving = store.save(CHANGES);
    const savingWhileRunning = store.saving;
    const saved = await saving;

    // then
    expect(savingWhileRunning).toBe(true);
    expect(saved).toBe(true);
    expect(andyInvoice.PUT).toHaveBeenCalledWith('/invoices/{id}', {
      params: { path: { id: 'invoice-1' } },
      body: { ...CHANGES, version: 3 },
    });
    expect(store.invoice?.audit.version).toBe(4);
    expect(store.saving).toBe(false);
    expect(store.saveError).toBeNull();
  });

  it.each([
    [409, 'conflict'],
    [400, 'invalid'],
    [500, 'failed'],
  ] as const)('that a status %i while saving should result into the save error %s', async (status, error) => {
    // given
    const { store, andyInvoice } = await loadedStore();
    andyInvoice.PUT.mockResolvedValueOnce(failedResponse(status));

    // when
    const saved = await store.save(CHANGES);

    // then
    expect(saved).toBe(false);
    expect(store.saveError).toBe(error);
    expect(store.invoice).toEqual(INVOICE);
  });

  it('that an unreachable backend while saving should result into a failed save', async () => {
    // given
    const { store, andyInvoice } = await loadedStore();
    andyInvoice.PUT.mockRejectedValueOnce(new Error('network down'));

    // when
    const saved = await store.save(CHANGES);

    // then
    expect(saved).toBe(false);
    expect(store.saveError).toBe('failed');
  });

  it('that saving without loaded invoice should result into no request', async () => {
    // given
    const { store, andyInvoice } = createStore(fakeAndyInvoiceClient(undefined, null));
    await store.load('unknown');

    // when
    const saved = await store.save(CHANGES);
    const savedWithoutId = await createStore(andyInvoice).store.save(CHANGES);

    // then
    expect(saved).toBe(false);
    expect(savedWithoutId).toBe(false);
    expect(andyInvoice.PUT).not.toHaveBeenCalled();
  });

  it('that completing should result into the completed invoice', async () => {
    // given
    const { store, andyInvoice } = await loadedStore();
    const completed: InvoiceDto = { ...withVersion(4), data: { ...INVOICE.data, status: 'PAID' } };
    andyInvoice.POST.mockResolvedValueOnce(invoiceResponse(completed));

    // when
    const completing = store.pay();
    const changingWhileRunning = store.statusChanging;
    await completing;

    // then
    expect(changingWhileRunning).toBe(true);
    expect(andyInvoice.POST).toHaveBeenCalledWith('/invoices/{id}/pay', { params: { path: { id: 'invoice-1' } } });
    expect(store.invoice?.data.status).toBe('PAID');
    expect(store.statusChanging).toBe(false);
  });

  it('that reopening should result into a request to reopen', async () => {
    // given
    const { store, andyInvoice } = await loadedStore();

    // when
    await store.reopen();

    // then
    expect(andyInvoice.POST).toHaveBeenCalledWith('/invoices/{id}/reopen', { params: { path: { id: 'invoice-1' } } });
    expect(store.statusError).toBe(false);
  });

  it('that a rejected status change should result into a status error', async () => {
    // given
    const { store, andyInvoice } = await loadedStore();
    andyInvoice.POST.mockResolvedValueOnce(failedResponse(404));

    // when
    await store.pay();

    // then
    expect(store.statusError).toBe(true);
    expect(store.invoice).toEqual(INVOICE);
  });

  it('that an unreachable backend while changing the status should result into a status error', async () => {
    // given
    const { store, andyInvoice } = await loadedStore();
    andyInvoice.POST.mockRejectedValueOnce(new Error('network down'));

    // when
    await store.reopen();

    // then
    expect(store.statusError).toBe(true);
    expect(store.statusChanging).toBe(false);
  });

  it('that changing the status without invoice should result into no request', async () => {
    // given
    const { store, andyInvoice } = createStore();

    // when
    await store.pay();

    // then
    expect(andyInvoice.POST).not.toHaveBeenCalled();
  });
});
