import { makeAutoObservable } from 'mobx';

import type { AndyPushConnector, AndyTenantClient, PushConnection, ShoppingItemDto } from '../api';
import type { ConnectionState } from './InputStore';

const LIST_PATH = '/shopping-items';
const ITEM_PATH = '/shopping-items/{id}';
const CHECK_PATH = '/shopping-items/{id}/check';
const UNCHECK_PATH = '/shopping-items/{id}/uncheck';
const CHECKED_PATH = '/shopping-items/checked';
const HTTP_BAD_REQUEST = 400;
const HTTP_CONFLICT = 409;

export const MAX_QUANTITY = 999;
export const MAX_TEXT_LENGTH = 200;

export type ShoppingError = 'invalid' | 'conflict' | 'failed';

/**
 * The shopping list of the tenant: all items with their live updates and the actions on them.
 * State lives in private `_` fields; every change goes through a setter, which MobX turns into an action.
 */
export class ShoppingStore {
  private _items: ShoppingItemDto[] = [];
  private _loading = false;
  private _loadError = false;
  private _error: ShoppingError | null = null;
  private _pending: string[] = [];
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
    makeAutoObservable<ShoppingStore, 'client' | 'connectPush' | 'pushConnection' | 'wasConnected' | 'latestRequest'>(
      this,
      { client: false, connectPush: false, pushConnection: false, wasConnected: false, latestRequest: false },
    );
  }

  get items(): ShoppingItemDto[] {
    return this._items;
  }

  private set items(items: ShoppingItemDto[]) {
    this._items = items;
  }

  /** The items still to buy, in the order of the service. */
  get open(): ShoppingItemDto[] {
    return this.items.filter((item) => !item.data.checked);
  }

  get checked(): ShoppingItemDto[] {
    return this.items.filter((item) => item.data.checked);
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

  get error(): ShoppingError | null {
    return this._error;
  }

  private set error(error: ShoppingError | null) {
    this._error = error;
  }

  get connection(): ConnectionState {
    return this._connection;
  }

  private set connection(connection: ConnectionState) {
    this._connection = connection;
  }

  isPending(id: string): boolean {
    return this._pending.includes(id);
  }

  private setPending(id: string, pending: boolean): void {
    this._pending = pending ? [...this._pending, id] : this._pending.filter((other) => other !== id);
  }

  async load(): Promise<void> {
    const request = ++this.latestRequest;
    this.loading = true;
    try {
      const { data } = await this.client.GET(LIST_PATH);
      if (request !== this.latestRequest) {
        return;
      }
      this.loadError = data === undefined;
      if (data !== undefined) {
        this.items = data.items;
      }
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

  /** Adds an item (an open item with the same text gets the quantity added); returns whether it was accepted. */
  async add(text: string, quantity: number): Promise<boolean> {
    return this.act(async () => this.client.POST(LIST_PATH, { body: { text, quantity } }));
  }

  async toggle(item: ShoppingItemDto): Promise<void> {
    await this.actOn(item.id, async () =>
      this.client.POST(item.data.checked ? UNCHECK_PATH : CHECK_PATH, { params: { path: { id: item.id } } }),
    );
  }

  /** Saves text and quantity against the loaded version; returns whether they were saved. */
  async save(item: ShoppingItemDto, text: string, quantity: number): Promise<boolean> {
    return this.actOn(item.id, async () =>
      this.client.PUT(ITEM_PATH, {
        params: { path: { id: item.id } },
        body: { text, quantity, version: item.audit.version },
      }),
    );
  }

  async remove(item: ShoppingItemDto): Promise<void> {
    await this.actOn(item.id, async () => this.client.DELETE(ITEM_PATH, { params: { path: { id: item.id } } }));
  }

  async removeChecked(): Promise<void> {
    await this.act(async () => this.client.DELETE(CHECKED_PATH));
  }

  clearError(): void {
    this.error = null;
  }

  connect(): void {
    this.pushConnection ??= this.connectPush({
      onSignal: () => void this.load(),
      onConnected: () => {
        const reconnected = this.wasConnected;
        this.wasConnected = true;
        this.connection = 'connected';
        // Signals sent while the connection was interrupted are lost, so the list is reloaded once.
        if (reconnected) {
          void this.load();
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

  private async actOn(id: string, request: () => Promise<{ response: Response }>): Promise<boolean> {
    this.setPending(id, true);
    try {
      return await this.act(request);
    } finally {
      this.setPending(id, false);
    }
  }

  /** Sends the request and reloads the list; a conflict or refusal is kept as the error. */
  private async act(request: () => Promise<{ response: Response }>): Promise<boolean> {
    this.error = null;
    try {
      const { response } = await request();
      if (!response.ok) {
        this.error = this.errorOf(response.status);
        if (response.status === HTTP_CONFLICT) {
          await this.load();
        }
        return false;
      }
    } catch {
      this.error = 'failed';
      return false;
    }
    await this.load();
    return true;
  }

  private errorOf(status: number): ShoppingError {
    if (status === HTTP_BAD_REQUEST) {
      return 'invalid';
    }
    return status === HTTP_CONFLICT ? 'conflict' : 'failed';
  }
}
