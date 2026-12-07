import { makeAutoObservable } from 'mobx';

import type { AndyAdminClient, TenantDto, TenantUpdateDto } from '../api';
import { saveErrorOf, type LoadState, type SaveError } from './loadState';
import type { TenantAction } from './tenantActions';

const TENANT_PATH = '/tenants/{id}';
const HTTP_NOT_FOUND = 404;
const HTTP_CONFLICT = 409;

const ACTION_PATHS = {
  lock: '/tenants/{id}/lock',
  unlock: '/tenants/{id}/unlock',
  'request-deletion': '/tenants/{id}/request-deletion',
  'delete-now': '/tenants/{id}/delete-now',
  retry: '/tenants/{id}/retry',
} as const satisfies Record<TenantAction, string>;

export type TenantChanges = Omit<TenantUpdateDto, 'version'>;
/** A conflict means the status does not allow the action anymore, e.g. because andy reported in between. */
export type ActionError = 'conflict' | 'failed';

/** One tenant on its detail page: loading, editing and the actions of its status. */
export class TenantStore {
  private _id: string | null = null;
  private _tenant: TenantDto | null = null;
  private _loadState: LoadState = 'idle';
  private _saving = false;
  private _saveError: SaveError | null = null;
  private _runningAction: TenantAction | null = null;
  private _actionError: ActionError | null = null;

  private readonly client: AndyAdminClient;

  constructor(client: AndyAdminClient) {
    this.client = client;
    makeAutoObservable<TenantStore, 'client'>(this, { client: false });
  }

  get id(): string | null {
    return this._id;
  }

  private set id(id: string | null) {
    this._id = id;
  }

  get tenant(): TenantDto | null {
    return this._tenant;
  }

  private set tenant(tenant: TenantDto | null) {
    this._tenant = tenant;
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

  get saveError(): SaveError | null {
    return this._saveError;
  }

  private set saveError(saveError: SaveError | null) {
    this._saveError = saveError;
  }

  get runningAction(): TenantAction | null {
    return this._runningAction;
  }

  private set runningAction(runningAction: TenantAction | null) {
    this._runningAction = runningAction;
  }

  get actionError(): ActionError | null {
    return this._actionError;
  }

  private set actionError(actionError: ActionError | null) {
    this._actionError = actionError;
  }

  async load(id: string): Promise<void> {
    if (id !== this.id) {
      this.tenant = null;
    }
    this.id = id;
    this.loadState = 'loading';
    this.saveError = null;
    this.actionError = null;
    try {
      const { data, response } = await this.client.GET(TENANT_PATH, { params: { path: { id } } });
      if (id !== this.id) {
        return;
      }
      if (data === undefined) {
        this.tenant = null;
        this.loadState = response.status === HTTP_NOT_FOUND ? 'notFound' : 'failed';
        return;
      }
      this.tenant = data;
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
  async save(changes: TenantChanges): Promise<boolean> {
    const { id, tenant } = this;
    if (id === null || tenant === null) {
      return false;
    }
    this.saving = true;
    this.saveError = null;
    try {
      const { data, response } = await this.client.PUT(TENANT_PATH, {
        params: { path: { id } },
        body: { ...changes, version: tenant.audit.version },
      });
      if (data === undefined) {
        this.saveError = saveErrorOf(response.status);
        return false;
      }
      this.tenant = data;
      return true;
    } catch {
      this.saveError = 'failed';
      return false;
    } finally {
      this.saving = false;
    }
  }

  async run(action: TenantAction): Promise<void> {
    const { id } = this;
    if (id === null) {
      return;
    }
    this.runningAction = action;
    this.actionError = null;
    try {
      const { data, response } = await this.client.POST(ACTION_PATHS[action], { params: { path: { id } } });
      if (data === undefined) {
        this.actionError = response.status === HTTP_CONFLICT ? 'conflict' : 'failed';
        return;
      }
      this.tenant = data;
    } catch {
      this.actionError = 'failed';
    } finally {
      this.runningAction = null;
    }
  }
}
