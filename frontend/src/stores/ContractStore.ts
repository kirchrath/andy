import { makeAutoObservable } from 'mobx';

import type { AndyTenantClient, ContractContentDto, ContractDto } from '../api';
import type { LoadState } from './TaskStore';

const LIST_PATH = '/contracts';
const CONTRACT_PATH = '/contracts/{id}';
const TERMINATE_PATH = '/contracts/{id}/terminate';
const REACTIVATE_PATH = '/contracts/{id}/reactivate';
const HTTP_BAD_REQUEST = 400;
const HTTP_NOT_FOUND = 404;
const HTTP_CONFLICT = 409;

export type ContractSaveError = 'conflict' | 'invalid' | 'failed';

/**
 * One contract on its detail page: loading, editing, terminating, reactivating and deleting.
 * State lives in private `_` fields; every change goes through a setter, which MobX turns into an action.
 */
export class ContractStore {
  private _id: string | null = null;
  private _contract: ContractDto | null = null;
  private _loadState: LoadState = 'idle';
  private _saving = false;
  private _saveError: ContractSaveError | null = null;

  private readonly client: AndyTenantClient;

  constructor(client: AndyTenantClient) {
    this.client = client;
    makeAutoObservable<ContractStore, 'client'>(this, { client: false });
  }

  get id(): string | null {
    return this._id;
  }

  private set id(id: string | null) {
    this._id = id;
  }

  get contract(): ContractDto | null {
    return this._contract;
  }

  private set contract(contract: ContractDto | null) {
    this._contract = contract;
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

  get saveError(): ContractSaveError | null {
    return this._saveError;
  }

  private set saveError(saveError: ContractSaveError | null) {
    this._saveError = saveError;
  }

  clearError(): void {
    this.saveError = null;
  }

  /** Creates a contract; returns its id or `null` if it was refused. */
  async create(content: ContractContentDto): Promise<string | null> {
    this.saving = true;
    this.saveError = null;
    try {
      const { data, response } = await this.client.POST(LIST_PATH, { body: content });
      if (data === undefined) {
        this.saveError = this.saveErrorOf(response.status);
        return null;
      }
      return data.id;
    } catch {
      this.saveError = 'failed';
      return null;
    } finally {
      this.saving = false;
    }
  }

  async load(id: string): Promise<void> {
    if (id !== this.id) {
      this.contract = null;
    }
    this.id = id;
    this.loadState = 'loading';
    this.saveError = null;
    try {
      const { data, response } = await this.client.GET(CONTRACT_PATH, { params: { path: { id } } });
      if (id !== this.id) {
        return;
      }
      if (data === undefined) {
        this.contract = null;
        this.loadState = response.status === HTTP_NOT_FOUND ? 'notFound' : 'failed';
        return;
      }
      this.contract = data;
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

  /** Saves the content against the loaded version; returns whether it was saved. */
  async save(content: ContractContentDto): Promise<boolean> {
    const { id, contract } = this;
    if (id === null || contract === null) {
      return false;
    }
    return this.change(async () =>
      this.client.PUT(CONTRACT_PATH, {
        params: { path: { id } },
        body: { content, version: contract.audit.version },
      }),
    );
  }

  /** The contract ends on the given day (`yyyy-mm-dd`). */
  async terminate(endDate: string): Promise<boolean> {
    const { id } = this;
    if (id === null) {
      return false;
    }
    return this.change(async () => this.client.POST(TERMINATE_PATH, { params: { path: { id } }, body: { endDate } }));
  }

  async reactivate(): Promise<boolean> {
    const { id } = this;
    if (id === null) {
      return false;
    }
    return this.change(async () => this.client.POST(REACTIVATE_PATH, { params: { path: { id } } }));
  }

  /** Deletes the contract; returns whether it is gone. */
  async remove(): Promise<boolean> {
    const { id } = this;
    if (id === null) {
      return false;
    }
    this.saving = true;
    this.saveError = null;
    try {
      const { response } = await this.client.DELETE(CONTRACT_PATH, { params: { path: { id } } });
      if (!response.ok) {
        this.saveError = 'failed';
        return false;
      }
      return true;
    } catch {
      this.saveError = 'failed';
      return false;
    } finally {
      this.saving = false;
    }
  }

  private async change(request: () => Promise<{ data?: ContractDto; response: Response }>): Promise<boolean> {
    this.saving = true;
    this.saveError = null;
    try {
      const { data, response } = await request();
      if (data === undefined) {
        this.saveError = this.saveErrorOf(response.status);
        return false;
      }
      this.contract = data;
      return true;
    } catch {
      this.saveError = 'failed';
      return false;
    } finally {
      this.saving = false;
    }
  }

  private saveErrorOf(status: number): ContractSaveError {
    if (status === HTTP_CONFLICT) {
      return 'conflict';
    }
    return status === HTTP_BAD_REQUEST ? 'invalid' : 'failed';
  }
}
