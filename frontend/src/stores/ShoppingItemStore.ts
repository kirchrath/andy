import { makeAutoObservable } from 'mobx';

import type { AndyShoppingClient, ShoppingItemDto, ShoppingItemUpdateDto } from '../api';
import type { LoadState } from './TaskStore';

const ITEM_PATH = '/shopping-items/{id}';
const BUY_PATH = '/shopping-items/{id}/buy';
const REMOVE_PATH = '/shopping-items/{id}/remove';
const REOPEN_PATH = '/shopping-items/{id}/reopen';
const HTTP_BAD_REQUEST = 400;
const HTTP_NOT_FOUND = 404;
const HTTP_CONFLICT = 409;

export type ShoppingItemSaveError = 'conflict' | 'invalid' | 'failed';
export type ShoppingItemChanges = Omit<ShoppingItemUpdateDto, 'version'>;

/**
 * One item on its detail page: loading, editing, buying, removing and reopening.
 * State lives in private `_` fields; every change goes through a setter, which MobX turns into an action.
 */
export class ShoppingItemStore {
  private _id: string | null = null;
  private _item: ShoppingItemDto | null = null;
  private _loadState: LoadState = 'idle';
  private _saving = false;
  private _saveError: ShoppingItemSaveError | null = null;
  private _statusChanging = false;
  private _statusError = false;

  private readonly client: AndyShoppingClient;

  constructor(client: AndyShoppingClient) {
    this.client = client;
    makeAutoObservable<ShoppingItemStore, 'client'>(this, { client: false });
  }

  get id(): string | null {
    return this._id;
  }

  private set id(id: string | null) {
    this._id = id;
  }

  get item(): ShoppingItemDto | null {
    return this._item;
  }

  private set item(item: ShoppingItemDto | null) {
    this._item = item;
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

  get saveError(): ShoppingItemSaveError | null {
    return this._saveError;
  }

  private set saveError(saveError: ShoppingItemSaveError | null) {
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
      this.item = null;
    }
    this.id = id;
    this.loadState = 'loading';
    this.saveError = null;
    this.statusError = false;
    try {
      const { data, response } = await this.client.GET(ITEM_PATH, { params: { path: { id } } });
      if (id !== this.id) {
        return;
      }
      if (data === undefined) {
        this.item = null;
        this.loadState = response.status === HTTP_NOT_FOUND ? 'notFound' : 'failed';
        return;
      }
      this.item = data;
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
  async save(changes: ShoppingItemChanges): Promise<boolean> {
    const { id, item } = this;
    if (id === null || item === null) {
      return false;
    }
    this.saving = true;
    this.saveError = null;
    try {
      const { data, response } = await this.client.PUT(ITEM_PATH, {
        params: { path: { id } },
        body: { ...changes, version: item.audit.version },
      });
      if (data === undefined) {
        this.saveError = this.saveErrorOf(response.status);
        return false;
      }
      this.item = data;
      return true;
    } catch {
      this.saveError = 'failed';
      return false;
    } finally {
      this.saving = false;
    }
  }

  async buy(): Promise<void> {
    await this.changeStatus(BUY_PATH);
  }

  async remove(): Promise<void> {
    await this.changeStatus(REMOVE_PATH);
  }

  async reopen(): Promise<void> {
    await this.changeStatus(REOPEN_PATH);
  }

  private async changeStatus(path: typeof BUY_PATH | typeof REMOVE_PATH | typeof REOPEN_PATH): Promise<void> {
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
      this.item = data;
    } catch {
      this.statusError = true;
    } finally {
      this.statusChanging = false;
    }
  }

  private saveErrorOf(status: number): ShoppingItemSaveError {
    if (status === HTTP_CONFLICT) {
      return 'conflict';
    }
    return status === HTTP_BAD_REQUEST ? 'invalid' : 'failed';
  }
}
