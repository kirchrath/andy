import { makeAutoObservable } from 'mobx';

import type { AndyClient, AndyLocalClient, TenantListItemDto } from '../api';

const TENANTS_PATH = '/tenants';
const CONFLICT = 409;

export type TenantLoadState = 'idle' | 'loading' | 'loaded' | 'failed';

/** Why managing a tenant failed: `last` is the only tenant, which is not deleted. */
export type TenantManageError = 'failed' | 'last';

/**
 * The tenants of the signed-in user, loaded once before the app starts; the opened tenant is part of the address. In the local
 * edition (with the local client) the user also creates, renames and deletes tenants here.
 */
export class TenantStore {
  private _tenants: TenantListItemDto[] = [];
  private _loadState: TenantLoadState = 'idle';
  private _manageError: TenantManageError | undefined;
  private _managing = false;

  private readonly client: AndyClient;
  private readonly localClient: AndyLocalClient | undefined;

  constructor(client: AndyClient, localClient?: AndyLocalClient) {
    this.client = client;
    this.localClient = localClient;
    makeAutoObservable<TenantStore, 'client' | 'localClient'>(this, { client: false, localClient: false });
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

  /** Whether the user manages the tenants here (the local edition). */
  get manageable(): boolean {
    return this.localClient !== undefined;
  }

  get manageError(): TenantManageError | undefined {
    return this._manageError;
  }

  private set manageError(error: TenantManageError | undefined) {
    this._manageError = error;
  }

  get managing(): boolean {
    return this._managing;
  }

  private set managing(managing: boolean) {
    this._managing = managing;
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

  /** Creates a tenant; whether it worked. */
  create(name: string): Promise<boolean> {
    return this.manage((client) => client.POST('/tenants', { body: { name } }));
  }

  /** Renames a tenant; whether it worked. */
  rename(id: string, name: string): Promise<boolean> {
    return this.manage((client) => client.PUT('/tenants/{id}', { params: { path: { id } }, body: { name } }));
  }

  /** Deletes a tenant with all its data at once; whether it worked. The last tenant is refused (`manageError` is `last`). */
  remove(id: string): Promise<boolean> {
    return this.manage((client) => client.DELETE('/tenants/{id}', { params: { path: { id } } }));
  }

  private async manage(request: (client: AndyLocalClient) => Promise<{ response: Response }>): Promise<boolean> {
    if (this.localClient === undefined) {
      return false;
    }
    this.managing = true;
    this.manageError = undefined;
    try {
      const { response } = await request(this.localClient);
      if (!response.ok) {
        this.manageError = response.status === CONFLICT ? 'last' : 'failed';
        return false;
      }
      await this.refresh();
      return true;
    } catch {
      this.manageError = 'failed';
      return false;
    } finally {
      this.managing = false;
    }
  }

  /** Reads the list again without leaving the loaded state, so that the app stays open. */
  private async refresh(): Promise<void> {
    const { data } = await this.client.GET(TENANTS_PATH);
    if (data !== undefined) {
      this.tenants = data;
    }
  }
}
