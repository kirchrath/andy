import { makeAutoObservable, reaction } from 'mobx';

import type {
  AndyShoppingClient,
  AndyShoppingPushConnector,
  LifeAreaDto,
  PushConnection,
  ShoppingItemListItemDto,
} from '../api';
import type { ConnectionState } from './InboundEventStore';
import type { LifeAreaStore } from './LifeAreaStore';

const LIST_PATH = '/shopping-items';
const CATEGORIES_PATH = '/shopping-items/categories';
const CREATE_PATH = '/shopping-items';
const BUY_PATH = '/shopping-items/{id}/buy';
const REOPEN_PATH = '/shopping-items/{id}/reopen';
const REMOVE_BOUGHT_PATH = '/shopping-items/remove-bought';

/** The items of one category in the order of the list; the category is null for items without one. */
export interface ShoppingGroup {
  category: string | null;
  items: ShoppingItemListItemDto[];
}

/** What the user enters for a new item. */
export interface ShoppingDraft {
  area: LifeAreaDto;
  name: string;
  quantity?: number;
  unit?: string;
  category?: string;
}

/**
 * The shopping list: its items by category, ticking items off, adding items, clearing the bought ones and its live
 * updates.
 * State lives in private `_` fields; every change goes through a setter, which MobX turns into an action.
 */
export class ShoppingListStore {
  private _items: ShoppingItemListItemDto[] = [];
  private _categories: string[] = [];
  private _project: string | null = null;
  private _loading = false;
  private _loadError = false;
  private _actionError = false;
  private _pendingIds: string[] = [];
  private _connection: ConnectionState = 'idle';

  private readonly client: AndyShoppingClient;
  private readonly connectPush: AndyShoppingPushConnector;
  private readonly lifeAreaStore: LifeAreaStore;
  private pushConnection: PushConnection | null = null;
  private wasConnected = false;
  /** Only the response of the latest request is shown. */
  private latestRequest = 0;

  constructor(client: AndyShoppingClient, connectPush: AndyShoppingPushConnector, lifeAreaStore: LifeAreaStore) {
    this.client = client;
    this.connectPush = connectPush;
    this.lifeAreaStore = lifeAreaStore;
    makeAutoObservable<
      ShoppingListStore,
      'client' | 'connectPush' | 'lifeAreaStore' | 'pushConnection' | 'wasConnected' | 'latestRequest'
    >(this, {
      client: false,
      connectPush: false,
      lifeAreaStore: false,
      pushConnection: false,
      wasConnected: false,
      latestRequest: false,
    });
    // A list that is shown (connected) follows the shown areas at once; others load them when they are shown next.
    reaction(
      () => this.lifeAreaStore.query.area?.join(),
      () => {
        if (this.pushConnection !== null) {
          void this.loadInitial();
        }
      },
    );
  }

  get items(): ShoppingItemListItemDto[] {
    return this._items;
  }

  private set items(items: ShoppingItemListItemDto[]) {
    this._items = items;
  }

  /** The categories in use, as suggestions for the category of a new item. */
  get categories(): string[] {
    return this._categories;
  }

  private set categories(categories: string[]) {
    this._categories = categories;
  }

  /** The project the list is limited to, or null for all projects. */
  get project(): string | null {
    return this._project;
  }

  private set project(project: string | null) {
    this._project = project;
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

  get actionError(): boolean {
    return this._actionError;
  }

  private set actionError(actionError: boolean) {
    this._actionError = actionError;
  }

  get pendingIds(): string[] {
    return this._pendingIds;
  }

  private set pendingIds(pendingIds: string[]) {
    this._pendingIds = pendingIds;
  }

  get connection(): ConnectionState {
    return this._connection;
  }

  private set connection(connection: ConnectionState) {
    this._connection = connection;
  }

  /** The items by category as the service sorted them (items without category last). */
  get groups(): ShoppingGroup[] {
    const groups: ShoppingGroup[] = [];
    for (const item of this.items) {
      const category = item.category ?? null;
      const group = groups.find((other) => other.category === category);
      if (group === undefined) {
        groups.push({ category, items: [item] });
      } else {
        group.items.push(item);
      }
    }
    return groups;
  }

  get openCount(): number {
    return this.items.filter((item) => item.status === 'OPEN').length;
  }

  get boughtCount(): number {
    return this.items.length - this.openCount;
  }

  isPending(id: string): boolean {
    return this.pendingIds.includes(id);
  }

  /** Loads the list and the categories for the shown areas and the chosen project. */
  async loadInitial(): Promise<void> {
    const request = ++this.latestRequest;
    const area = this.lifeAreaStore.query;
    const project = this.project === null ? {} : { project: this.project };
    this.loading = true;
    try {
      const [list, categories] = await Promise.all([
        this.client.GET(LIST_PATH, { params: { query: { ...area, ...project } } }),
        this.client.GET(CATEGORIES_PATH, { params: { query: area } }),
      ]);
      if (request !== this.latestRequest) {
        return;
      }
      if (list.data === undefined) {
        this.loadError = true;
        return;
      }
      this.loadError = false;
      this.items = list.data.items;
      this.categories = categories.data ?? [];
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

  async refresh(): Promise<void> {
    await this.loadInitial();
  }

  async changeProject(project: string | null): Promise<void> {
    if (project === this.project) {
      return;
    }
    this.project = project;
    await this.loadInitial();
  }

  /** Ticks an open item off, or puts a bought one back on the list. */
  async toggle(item: ShoppingItemListItemDto): Promise<void> {
    this.pendingIds = [...this.pendingIds, item.id];
    this.actionError = false;
    try {
      const path = item.status === 'OPEN' ? BUY_PATH : REOPEN_PATH;
      const { response } = await this.client.POST(path, { params: { path: { id: item.id } } });
      if (!response.ok) {
        this.actionError = true;
        return;
      }
    } catch {
      this.actionError = true;
      return;
    } finally {
      this.pendingIds = this.pendingIds.filter((id) => id !== item.id);
    }
    await this.refresh();
  }

  /** Adds an item to the list; returns whether it was added. */
  async add(draft: ShoppingDraft): Promise<boolean> {
    this.actionError = false;
    try {
      const { response } = await this.client.POST(CREATE_PATH, {
        body: {
          area: draft.area,
          name: draft.name,
          ...(draft.quantity === undefined ? {} : { quantity: draft.quantity }),
          ...(draft.unit === undefined ? {} : { unit: draft.unit }),
          ...(draft.category === undefined ? {} : { category: draft.category }),
        },
      });
      if (!response.ok) {
        this.actionError = true;
        return false;
      }
    } catch {
      this.actionError = true;
      return false;
    }
    await this.refresh();
    return true;
  }

  /** Takes all bought items of the shown areas off the list. */
  async removeBought(): Promise<void> {
    this.actionError = false;
    try {
      const { response } = await this.client.POST(REMOVE_BOUGHT_PATH, {
        params: { query: this.lifeAreaStore.query },
      });
      if (!response.ok) {
        this.actionError = true;
        return;
      }
    } catch {
      this.actionError = true;
      return;
    }
    await this.refresh();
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
}
