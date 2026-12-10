import { makeAutoObservable } from 'mobx';

import type { AndyTenantClient, ElementTypeDto, ElementTypeSettingDto } from '../api';

const LIST_PATH = '/settings/element-types';
const TYPE_PATH = '/settings/element-types/{type}';
const HTTP_FORBIDDEN = 403;

export type ElementTypeLoadState = 'idle' | 'loading' | 'loaded' | 'failed' | 'forbidden';

/**
 * The element types the analysis looks for (owners only).
 * State lives in private `_` fields; every change goes through a setter, which MobX turns into an action.
 */
export class ElementTypeStore {
  private _items: ElementTypeSettingDto[] = [];
  private _loadState: ElementTypeLoadState = 'idle';
  private _pending: ElementTypeDto[] = [];
  private _error = false;

  private readonly client: AndyTenantClient;

  constructor(client: AndyTenantClient) {
    this.client = client;
    makeAutoObservable<ElementTypeStore, 'client'>(this, { client: false });
  }

  get items(): ElementTypeSettingDto[] {
    return this._items;
  }

  private set items(items: ElementTypeSettingDto[]) {
    this._items = items;
  }

  get loadState(): ElementTypeLoadState {
    return this._loadState;
  }

  private set loadState(loadState: ElementTypeLoadState) {
    this._loadState = loadState;
  }

  /** Whether the last change failed. */
  get error(): boolean {
    return this._error;
  }

  private set error(error: boolean) {
    this._error = error;
  }

  isPending(type: ElementTypeDto): boolean {
    return this._pending.includes(type);
  }

  private set pending(pending: ElementTypeDto[]) {
    this._pending = pending;
  }

  async load(): Promise<void> {
    this.loadState = 'loading';
    try {
      const { data, response } = await this.client.GET(LIST_PATH);
      if (data === undefined) {
        this.loadState = response.status === HTTP_FORBIDDEN ? 'forbidden' : 'failed';
        return;
      }
      this.items = data.items;
      this.loadState = 'loaded';
    } catch {
      this.loadState = 'failed';
    }
  }

  async setActive(type: ElementTypeDto, active: boolean): Promise<void> {
    this.error = false;
    this.pending = [...this._pending, type];
    try {
      const { data } = await this.client.PUT(TYPE_PATH, { params: { path: { type } }, body: { active } });
      if (data === undefined) {
        this.error = true;
        return;
      }
      this.items = this.items.map((item) => (item.type === type ? data : item));
    } catch {
      this.error = true;
    } finally {
      this.pending = this._pending.filter((pending) => pending !== type);
    }
  }
}
