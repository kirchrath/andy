import { makeAutoObservable } from 'mobx';

import type { AndyAdminClient, TenantListItemDto } from '../api';
import type { LoadState } from './loadState';

const TENANTS_PATH = '/tenants';
export const TENANT_PAGE_SIZE = 20;

/** The tenants page by page, ordered by name. */
export class TenantListStore {
  private _items: TenantListItemDto[] = [];
  private _page = 0;
  private _totalPages = 0;
  private _totalCount = 0;
  private _loadState: LoadState = 'idle';
  private _request = 0;

  private readonly client: AndyAdminClient;

  constructor(client: AndyAdminClient) {
    this.client = client;
    makeAutoObservable<TenantListStore, 'client'>(this, { client: false });
  }

  get items(): TenantListItemDto[] {
    return this._items;
  }

  private set items(items: TenantListItemDto[]) {
    this._items = items;
  }

  get page(): number {
    return this._page;
  }

  private set page(page: number) {
    this._page = page;
  }

  get totalPages(): number {
    return this._totalPages;
  }

  private set totalPages(totalPages: number) {
    this._totalPages = totalPages;
  }

  get totalCount(): number {
    return this._totalCount;
  }

  private set totalCount(totalCount: number) {
    this._totalCount = totalCount;
  }

  get loadState(): LoadState {
    return this._loadState;
  }

  private set loadState(loadState: LoadState) {
    this._loadState = loadState;
  }

  private get request(): number {
    return this._request;
  }

  private set request(request: number) {
    this._request = request;
  }

  get hasPrevious(): boolean {
    return this.page > 0;
  }

  get hasNext(): boolean {
    return this.page + 1 < this.totalPages;
  }

  /** Loads a page; an answer to an older request is dropped. */
  async load(page = this.page): Promise<void> {
    const request = this.request + 1;
    this.request = request;
    this.page = page;
    this.loadState = 'loading';
    try {
      const { data } = await this.client.GET(TENANTS_PATH, {
        params: { query: { page, size: TENANT_PAGE_SIZE } },
      });
      if (request !== this.request) {
        return;
      }
      if (data === undefined) {
        this.loadState = 'failed';
        return;
      }
      this.items = data.items;
      this.totalPages = data.totalPages;
      this.totalCount = data.totalCount;
      this.loadState = 'loaded';
    } catch {
      if (request === this.request) {
        this.loadState = 'failed';
      }
    }
  }
}
