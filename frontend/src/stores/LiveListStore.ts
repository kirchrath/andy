import { makeAutoObservable } from 'mobx';

import type { AndyPushConnector, PushConnection } from '../api';
import type { ConnectionState } from './InputStore';

/** Loads the whole list; `undefined` means the service refused. */
export type ListFetcher<T> = () => Promise<T[] | undefined>;

/**
 * A list that is loaded as a whole and reloaded on every push signal (contracts, invoices).
 * State lives in private `_` fields; every change goes through a setter, which MobX turns into an action.
 */
export class LiveListStore<T> {
  private _items: T[] = [];
  private _loading = false;
  private _loadError = false;
  private _connection: ConnectionState = 'idle';

  private readonly fetcher: ListFetcher<T>;
  private readonly connectPush: AndyPushConnector;
  private pushConnection: PushConnection | null = null;
  private wasConnected = false;
  /** Only the response of the latest request is shown. */
  private latestRequest = 0;

  constructor(fetcher: ListFetcher<T>, connectPush: AndyPushConnector) {
    this.fetcher = fetcher;
    this.connectPush = connectPush;
    makeAutoObservable<
      LiveListStore<T>,
      'fetcher' | 'connectPush' | 'pushConnection' | 'wasConnected' | 'latestRequest'
    >(this, { fetcher: false, connectPush: false, pushConnection: false, wasConnected: false, latestRequest: false });
  }

  get items(): T[] {
    return this._items;
  }

  private set items(items: T[]) {
    this._items = items;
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

  get connection(): ConnectionState {
    return this._connection;
  }

  private set connection(connection: ConnectionState) {
    this._connection = connection;
  }

  async load(): Promise<void> {
    const request = ++this.latestRequest;
    this.loading = true;
    try {
      const items = await this.fetcher();
      if (request !== this.latestRequest) {
        return;
      }
      this.loadError = items === undefined;
      if (items !== undefined) {
        this.items = items;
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
}
