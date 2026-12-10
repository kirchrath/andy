import { makeAutoObservable } from 'mobx';

import type { AndyPushConnector, AndyTenantClient, InputListItemDto, PushConnection } from '../api';

export const PAGE_SIZE = 10;
/** Largest page andy returns; a refresh of more visible entries is limited to it. */
export const MAX_PAGE_SIZE = 100;
const HTTP_BAD_REQUEST = 400;
const LIST_PATH = '/inputs';
const RETRY_PATH = '/inputs/{id}/retry';

export type ConnectionState = 'idle' | 'connected' | 'disconnected';
export type SubmitError = 'invalid' | 'failed';

/**
 * Inputs of the user: submitting inputs, the list of recent inputs and its live updates.
 * State lives in private `_` fields; every change goes through a setter, which MobX turns into an action.
 */
export class InputStore {
  private _items: InputListItemDto[] = [];
  private _totalCount = 0;
  private _loading = false;
  private _loadError = false;
  private _submitting = false;
  private _submitError: SubmitError | null = null;
  private _retryError = false;
  private _connection: ConnectionState = 'idle';

  private readonly client: AndyTenantClient;
  private readonly connectPush: AndyPushConnector;
  private pushConnection: PushConnection | null = null;
  private wasConnected = false;
  /** Only the response of the latest request is shown. */
  private latestRequest = 0;

  constructor(client: AndyTenantClient, connectPush: AndyPushConnector) {
    this.client = client;
    this.connectPush = connectPush;
    makeAutoObservable<InputStore, 'client' | 'connectPush' | 'pushConnection' | 'wasConnected' | 'latestRequest'>(
      this,
      {
        client: false,
        connectPush: false,
        pushConnection: false,
        wasConnected: false,
        latestRequest: false,
      },
    );
  }

  get items(): InputListItemDto[] {
    return this._items;
  }

  private set items(items: InputListItemDto[]) {
    this._items = items;
  }

  get totalCount(): number {
    return this._totalCount;
  }

  private set totalCount(totalCount: number) {
    this._totalCount = totalCount;
  }

  get loading(): boolean {
    return this._loading;
  }

  private set loading(loading: boolean) {
    this._loading = loading;
  }

  get loadError(): boolean {
    return this._loadError;
  }

  private set loadError(loadError: boolean) {
    this._loadError = loadError;
  }

  get submitting(): boolean {
    return this._submitting;
  }

  private set submitting(submitting: boolean) {
    this._submitting = submitting;
  }

  get submitError(): SubmitError | null {
    return this._submitError;
  }

  private set submitError(submitError: SubmitError | null) {
    this._submitError = submitError;
  }

  get retryError(): boolean {
    return this._retryError;
  }

  private set retryError(retryError: boolean) {
    this._retryError = retryError;
  }

  get connection(): ConnectionState {
    return this._connection;
  }

  private set connection(connection: ConnectionState) {
    this._connection = connection;
  }

  get hasMore(): boolean {
    return this.items.length < this.totalCount;
  }

  async loadInitial(): Promise<void> {
    await this.load(0, PAGE_SIZE, 'replace');
  }

  async loadMore(): Promise<void> {
    await this.load(Math.floor(this.items.length / PAGE_SIZE), PAGE_SIZE, 'append');
  }

  /** Reloads all visible entries, e.g. after a push signal. */
  async refresh(): Promise<void> {
    await this.load(0, Math.min(Math.max(this.items.length, PAGE_SIZE), MAX_PAGE_SIZE), 'replace');
  }

  /** Returns whether the input was accepted. */
  async submit(text: string, projectId?: string): Promise<boolean> {
    this.submitting = true;
    this.submitError = null;
    try {
      const { response } = await this.client.POST(LIST_PATH, {
        body: { text, ...(projectId === undefined ? {} : { projectId }) },
      });
      if (!response.ok) {
        this.submitError = response.status === HTTP_BAD_REQUEST ? 'invalid' : 'failed';
        return false;
      }
    } catch {
      this.submitError = 'failed';
      return false;
    } finally {
      this.submitting = false;
    }
    await this.refresh();
    return true;
  }

  /** Queues an input whose analysis failed for the analysis again; returns whether it was accepted. */
  async retryAnalysis(id: string): Promise<boolean> {
    this.retryError = false;
    try {
      const { response } = await this.client.POST(RETRY_PATH, { params: { path: { id } } });
      if (!response.ok) {
        this.retryError = true;
        return false;
      }
    } catch {
      this.retryError = true;
      return false;
    }
    await this.refresh();
    return true;
  }

  connect(): void {
    this.pushConnection ??= this.connectPush({
      onSignal: () => void this.refresh(),
      onConnected: () => {
        const reconnected = this.wasConnected;
        this.wasConnected = true;
        this.connection = 'connected';
        // Signals sent while the connection was interrupted are lost, so the list is reloaded once.
        if (reconnected) {
          void this.refresh();
        }
      },
      onDisconnected: () => {
        this.connection = 'disconnected';
      },
    });
  }

  async disconnect(): Promise<void> {
    const connection = this.pushConnection;
    this.pushConnection = null;
    this.wasConnected = false;
    this.connection = 'idle';
    await connection?.close();
  }

  private async load(page: number, size: number, mode: 'replace' | 'append'): Promise<void> {
    const request = ++this.latestRequest;
    this.loading = true;
    try {
      const { data } = await this.client.GET(LIST_PATH, {
        params: { query: { page, size } },
      });
      if (request !== this.latestRequest) {
        return;
      }
      if (data === undefined) {
        this.loadError = true;
        return;
      }
      this.loadError = false;
      this.totalCount = data.totalCount;
      this.items = mode === 'replace' ? data.items : this.appendNew(data.items);
    } catch {
      if (request === this.latestRequest) {
        this.loadError = true;
      }
    } finally {
      if (request === this.latestRequest) {
        this.loading = false;
      }
    }
  }

  /** New inputs shift the pages, so entries already shown are skipped. */
  private appendNew(items: InputListItemDto[]): InputListItemDto[] {
    const known = new Set(this.items.map((item) => item.id));
    return [...this.items, ...items.filter((item) => !known.has(item.id))];
  }
}
