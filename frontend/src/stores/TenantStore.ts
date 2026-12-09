import { makeAutoObservable } from 'mobx';

import type { AndyClient, TenantListItemDto } from '../api';

const TENANTS_PATH = '/tenants';

export type TenantLoadState = 'idle' | 'loading' | 'loaded' | 'failed';

/** The tenants of the signed-in user, loaded once before the app starts; the opened tenant is part of the address. */
export class TenantStore {
  private _tenants: TenantListItemDto[] = [];
  private _loadState: TenantLoadState = 'idle';

  private readonly client: AndyClient;

  constructor(client: AndyClient) {
    this.client = client;
    makeAutoObservable<TenantStore, 'client'>(this, { client: false });
  }

  get tenants(): TenantListItemDto[] {
    return this._tenants;
  }

  private set tenants(tenants: TenantListItemDto[]) {
    this._tenants = tenants;
  }

  get loadState(): TenantLoadState {
    return this._loadState;
  }

  private set loadState(loadState: TenantLoadState) {
    this._loadState = loadState;
  }

  find(id: string): TenantListItemDto | undefined {
    return this.tenants.find((tenant) => tenant.id === id);
  }

  async load(): Promise<void> {
    this.loadState = 'loading';
    try {
      const { data } = await this.client.GET(TENANTS_PATH);
      if (data === undefined) {
        this.loadState = 'failed';
        return;
      }
      this.tenants = data;
      this.loadState = 'loaded';
    } catch {
      this.loadState = 'failed';
    }
  }
}
