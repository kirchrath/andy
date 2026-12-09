import { makeAutoObservable } from 'mobx';

import type { AndyTenantClient, InvoiceContentDto, InvoiceDto } from '../api';
import type { LoadState } from './TaskStore';

const LIST_PATH = '/invoices';
const INVOICE_PATH = '/invoices/{id}';
const PAY_PATH = '/invoices/{id}/pay';
const REOPEN_PATH = '/invoices/{id}/reopen';
const CANCEL_PATH = '/invoices/{id}/cancel';
const HTTP_BAD_REQUEST = 400;
const HTTP_NOT_FOUND = 404;
const HTTP_CONFLICT = 409;

export type InvoiceSaveError = 'conflict' | 'invalid' | 'failed';

/**
 * One invoice on its detail page: loading, editing, paying, reopening, cancelling and deleting.
 * State lives in private `_` fields; every change goes through a setter, which MobX turns into an action.
 */
export class InvoiceStore {
  private _id: string | null = null;
  private _invoice: InvoiceDto | null = null;
  private _loadState: LoadState = 'idle';
  private _saving = false;
  private _saveError: InvoiceSaveError | null = null;

  private readonly client: AndyTenantClient;

  constructor(client: AndyTenantClient) {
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

  clearError(): void {
    this.saveError = null;
  }

  /** Creates a invoice; returns its id or `null` if it was refused. */
  async create(content: InvoiceContentDto): Promise<string | null> {
    this.saving = true;
    this.saveError = null;
    try {
      const { data, response } = await this.client.POST(LIST_PATH, { body: content });
      if (data === undefined) {
        this.saveError = this.saveErrorOf(response.status);
        return null;
      }
      return data.id;
    } catch {
      this.saveError = 'failed';
      return null;
    } finally {
      this.saving = false;
    }
  }

  async load(id: string): Promise<void> {
    if (id !== this.id) {
      this.invoice = null;
    }
    this.id = id;
    this.loadState = 'loading';
    this.saveError = null;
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

  /** Saves the content against the loaded version; returns whether it was saved. */
  async save(content: InvoiceContentDto): Promise<boolean> {
    const { id, invoice } = this;
    if (id === null || invoice === null) {
      return false;
    }
    return this.change(async () =>
      this.client.PUT(INVOICE_PATH, {
        params: { path: { id } },
        body: { content, version: invoice.audit.version },
      }),
    );
  }

  async pay(): Promise<boolean> {
    return this.action(PAY_PATH);
  }

  async reopen(): Promise<boolean> {
    return this.action(REOPEN_PATH);
  }

  async cancel(): Promise<boolean> {
    return this.action(CANCEL_PATH);
  }

  /** Deletes the invoice; returns whether it is gone. */
  async remove(): Promise<boolean> {
    const { id } = this;
    if (id === null) {
      return false;
    }
    this.saving = true;
    this.saveError = null;
    try {
      const { response } = await this.client.DELETE(INVOICE_PATH, { params: { path: { id } } });
      if (!response.ok) {
        this.saveError = 'failed';
        return false;
      }
      return true;
    } catch {
      this.saveError = 'failed';
      return false;
    } finally {
      this.saving = false;
    }
  }

  private async action(path: typeof PAY_PATH | typeof REOPEN_PATH | typeof CANCEL_PATH): Promise<boolean> {
    const { id } = this;
    if (id === null) {
      return false;
    }
    return this.change(async () => this.client.POST(path, { params: { path: { id } } }));
  }

  private async change(request: () => Promise<{ data?: InvoiceDto; response: Response }>): Promise<boolean> {
    this.saving = true;
    this.saveError = null;
    try {
      const { data, response } = await request();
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

  private saveErrorOf(status: number): InvoiceSaveError {
    if (status === HTTP_CONFLICT) {
      return 'conflict';
    }
    return status === HTTP_BAD_REQUEST ? 'invalid' : 'failed';
  }
}
