import { makeAutoObservable } from 'mobx';

import type { AndyInvoiceClient, InvoiceDto, InvoiceUpdateDto } from '../api';
import type { LoadState } from './TaskStore';

const INVOICE_PATH = '/invoices/{id}';
const PAY_PATH = '/invoices/{id}/pay';
const CANCEL_PATH = '/invoices/{id}/cancel';
const REOPEN_PATH = '/invoices/{id}/reopen';
const HTTP_BAD_REQUEST = 400;
const HTTP_NOT_FOUND = 404;
const HTTP_CONFLICT = 409;

export type InvoiceSaveError = 'conflict' | 'invalid' | 'failed';
export type InvoiceChanges = Omit<InvoiceUpdateDto, 'version'>;

/**
 * One invoice on its detail page: loading, editing, paying, cancelling and reopening.
 * State lives in private `_` fields; every change goes through a setter, which MobX turns into an action.
 */
export class InvoiceStore {
  private _id: string | null = null;
  private _invoice: InvoiceDto | null = null;
  private _loadState: LoadState = 'idle';
  private _saving = false;
  private _saveError: InvoiceSaveError | null = null;
  private _statusChanging = false;
  private _statusError = false;

  private readonly client: AndyInvoiceClient;

  constructor(client: AndyInvoiceClient) {
    this.client = client;
    makeAutoObservable<InvoiceStore, 'client'>(this, { client: false });
  }

  get id(): string | null {
    return this._id;
  }

  private set id(id: string | null) {
    this._id = id;
  }

  get invoice(): InvoiceDto | null {
    return this._invoice;
  }

  private set invoice(invoice: InvoiceDto | null) {
    this._invoice = invoice;
  }

  get loadState(): LoadState {
    return this._loadState;
  }

  private set loadState(loadState: LoadState) {
    this._loadState = loadState;
  }

  get saving(): boolean {
    return this._saving;
  }

  private set saving(saving: boolean) {
    this._saving = saving;
  }

  get saveError(): InvoiceSaveError | null {
    return this._saveError;
  }

  private set saveError(saveError: InvoiceSaveError | null) {
    this._saveError = saveError;
  }

  get statusChanging(): boolean {
    return this._statusChanging;
  }

  private set statusChanging(statusChanging: boolean) {
    this._statusChanging = statusChanging;
  }

  get statusError(): boolean {
    return this._statusError;
  }

  private set statusError(statusError: boolean) {
    this._statusError = statusError;
  }

  async load(id: string): Promise<void> {
    if (id !== this.id) {
      this.invoice = null;
    }
    this.id = id;
    this.loadState = 'loading';
    this.saveError = null;
    this.statusError = false;
    try {
      const { data, response } = await this.client.GET(INVOICE_PATH, { params: { path: { id } } });
      if (id !== this.id) {
        return;
      }
      if (data === undefined) {
        this.invoice = null;
        this.loadState = response.status === HTTP_NOT_FOUND ? 'notFound' : 'failed';
        return;
      }
      this.invoice = data;
      this.loadState = 'loaded';
    } catch {
      if (id === this.id) {
        this.loadState = 'failed';
      }
    }
  }

  /** Loads the current state again, e.g. after a conflict. */
  async reload(): Promise<void> {
    if (this.id !== null) {
      await this.load(this.id);
    }
  }

  /** Saves the changes against the loaded version; returns whether they were saved. */
  async save(changes: InvoiceChanges): Promise<boolean> {
    const { id, invoice } = this;
    if (id === null || invoice === null) {
      return false;
    }
    this.saving = true;
    this.saveError = null;
    try {
      const { data, response } = await this.client.PUT(INVOICE_PATH, {
        params: { path: { id } },
        body: { ...changes, version: invoice.audit.version },
      });
      if (data === undefined) {
        this.saveError = this.saveErrorOf(response.status);
        return false;
      }
      this.invoice = data;
      return true;
    } catch {
      this.saveError = 'failed';
      return false;
    } finally {
      this.saving = false;
    }
  }

  async pay(): Promise<void> {
    await this.changeStatus(PAY_PATH);
  }

  async cancel(): Promise<void> {
    await this.changeStatus(CANCEL_PATH);
  }

  async reopen(): Promise<void> {
    await this.changeStatus(REOPEN_PATH);
  }

  private async changeStatus(path: typeof PAY_PATH | typeof CANCEL_PATH | typeof REOPEN_PATH): Promise<void> {
    const { id } = this;
    if (id === null) {
      return;
    }
    this.statusChanging = true;
    this.statusError = false;
    try {
      const { data } = await this.client.POST(path, { params: { path: { id } } });
      if (data === undefined) {
        this.statusError = true;
        return;
      }
      this.invoice = data;
    } catch {
      this.statusError = true;
    } finally {
      this.statusChanging = false;
    }
  }

  private saveErrorOf(status: number): InvoiceSaveError {
    if (status === HTTP_CONFLICT) {
      return 'conflict';
    }
    return status === HTTP_BAD_REQUEST ? 'invalid' : 'failed';
  }
}
