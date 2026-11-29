import { makeAutoObservable, reaction } from 'mobx';

import type {
  AndyProjectClient,
  AndyProjectPushConnector,
  ProjectListItemDto,
  ProjectStatusDto,
  PushConnection,
} from '../api';
import type { ConnectionState } from './InboundEventStore';
import type { LifeAreaStore } from './LifeAreaStore';

export const PROJECT_PAGE_SIZE = 20;
/** Largest page andy-project returns; a refresh of more visible entries is limited to it. */
export const PROJECT_MAX_PAGE_SIZE = 100;
const LIST_PATH = '/projects';
const CONFIRM_PATH = '/projects/{id}/confirm';
const REJECT_PATH = '/projects/{id}/reject';

export const ALL_PROJECTS = 'ALL';
export type ProjectFilter = ProjectStatusDto | typeof ALL_PROJECTS;

/**
 * The list of projects: filter, paging and its live updates.
 * State lives in private `_` fields; every change goes through a setter, which MobX turns into an action.
 */
export class ProjectListStore {
  private _items: ProjectListItemDto[] = [];
  private _totalCount = 0;
  private _filter: ProjectFilter = 'ACTIVE';
  private _loading = false;
  private _loadError = false;
  private _actionError = false;
  private _connection: ConnectionState = 'idle';

  private readonly client: AndyProjectClient;
  private readonly connectPush: AndyProjectPushConnector;
  private readonly lifeAreaStore: LifeAreaStore;
  private pushConnection: PushConnection | null = null;
  private wasConnected = false;
  /** Only the response of the latest request is shown, e.g. after switching the filter quickly. */
  private latestRequest = 0;

  constructor(client: AndyProjectClient, connectPush: AndyProjectPushConnector, lifeAreaStore: LifeAreaStore) {
    this.client = client;
    this.connectPush = connectPush;
    this.lifeAreaStore = lifeAreaStore;
    makeAutoObservable<
      ProjectListStore,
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
          void this.reload();
        }
      },
    );
  }

  get items(): ProjectListItemDto[] {
    return this._items;
  }

  private set items(items: ProjectListItemDto[]) {
    this._items = items;
  }

  get totalCount(): number {
    return this._totalCount;
  }

  private set totalCount(totalCount: number) {
    this._totalCount = totalCount;
  }

  get filter(): ProjectFilter {
    return this._filter;
  }

  private set filter(filter: ProjectFilter) {
    this._filter = filter;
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
    await this.load(0, PROJECT_PAGE_SIZE, 'replace');
  }

  async loadMore(): Promise<void> {
    await this.load(Math.floor(this.items.length / PROJECT_PAGE_SIZE), PROJECT_PAGE_SIZE, 'append');
  }

  /** Reloads all visible entries, e.g. after a push signal. */
  async refresh(): Promise<void> {
    await this.load(0, Math.min(Math.max(this.items.length, PROJECT_PAGE_SIZE), PROJECT_MAX_PAGE_SIZE), 'replace');
  }

  /** Confirms a proposal: it becomes an active project. */
  async confirm(id: string): Promise<void> {
    await this.transition(CONFIRM_PATH, id);
  }

  /** Rejects a proposal: the elements lose it. */
  async reject(id: string): Promise<void> {
    await this.transition(REJECT_PATH, id);
  }

  async changeFilter(filter: ProjectFilter): Promise<void> {
    if (filter === this.filter) {
      return;
    }
    this.filter = filter;
    await this.reload();
  }

  /** Starts again with the first page, e.g. for another filter or life area. */
  private async reload(): Promise<void> {
    this.items = [];
    this.totalCount = 0;
    await this.loadInitial();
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
    const area = this.lifeAreaStore.query;
    const query = this.filter === ALL_PROJECTS ? { page, size, ...area } : { page, size, status: this.filter, ...area };
    this.loading = true;
    try {
      const { data } = await this.client.GET(LIST_PATH, { params: { query } });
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

  private async transition(path: typeof CONFIRM_PATH | typeof REJECT_PATH, id: string): Promise<void> {
    this.actionError = false;
    try {
      const { data } = await this.client.POST(path, { params: { path: { id } } });
      if (data === undefined) {
        this.actionError = true;
        return;
      }
      await this.refresh();
    } catch {
      this.actionError = true;
    }
  }

  /** Changed projects shift the pages, so entries already shown are skipped. */
  private appendNew(items: ProjectListItemDto[]): ProjectListItemDto[] {
    const known = new Set(this.items.map((item) => item.id));
    return [...this.items, ...items.filter((item) => !known.has(item.id))];
  }
}
