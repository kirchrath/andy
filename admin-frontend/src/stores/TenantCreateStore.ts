import { makeAutoObservable } from 'mobx';

import type { AndyAdminClient, TenantCreateDto } from '../api';
import { saveErrorOf, type SaveError } from './loadState';

const TENANTS_PATH = '/tenants';

/** Creating a tenant; andy-admin starts it in PROVISIONING. */
export class TenantCreateStore {
  private _saving = false;
  private _error: SaveError | null = null;

  private readonly client: AndyAdminClient;

  constructor(client: AndyAdminClient) {
    this.client = client;
    makeAutoObservable<TenantCreateStore, 'client'>(this, { client: false });
  }

  get saving(): boolean {
    return this._saving;
  }

  private set saving(saving: boolean) {
    this._saving = saving;
  }

  get error(): SaveError | null {
    return this._error;
  }

  private set error(error: SaveError | null) {
    this._error = error;
  }

  reset(): void {
    this.error = null;
  }

  /** Returns the id of the new tenant, or null if it was not created. */
  async create(tenant: TenantCreateDto): Promise<string | null> {
    this.saving = true;
    this.error = null;
    try {
      const { data, response } = await this.client.POST(TENANTS_PATH, { body: tenant });
      if (data === undefined) {
        this.error = saveErrorOf(response.status);
        return null;
      }
      return data.id;
    } catch {
      this.error = 'failed';
      return null;
    } finally {
      this.saving = false;
    }
  }
}
