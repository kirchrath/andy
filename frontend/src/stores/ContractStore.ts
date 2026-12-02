import { makeAutoObservable } from 'mobx';

import type { AndyContractClient, ContractDto, ContractUpdateDto } from '../api';
import type { LoadState } from './TaskStore';

const CONTRACT_PATH = '/contracts/{id}';
const CANCEL_PATH = '/contracts/{id}/cancel';
const END_PATH = '/contracts/{id}/end';
const REACTIVATE_PATH = '/contracts/{id}/reactivate';
const HTTP_BAD_REQUEST = 400;
const HTTP_NOT_FOUND = 404;
const HTTP_CONFLICT = 409;

export type ContractSaveError = 'conflict' | 'invalid' | 'failed';
export type ContractChanges = Omit<ContractUpdateDto, 'version'>;

/**
 * One contract on its detail page: loading, editing, cancelling, ending and reactivating.
 * State lives in private `_` fields; every change goes through a setter, which MobX turns into an action.
 */
export class ContractStore {
  private _id: string | null = null;
  private _contract: ContractDto | null = null;
  private _loadState: LoadState = 'idle';
  private _saving = false;
  private _saveError: ContractSaveError | null = null;
  private _statusChanging = false;
  private _statusError = false;

  private readonly client: AndyContractClient;

  constructor(client: AndyContractClient) {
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
      this.contract = null;
    }
    this.id = id;
    this.loadState = 'loading';
    this.saveError = null;
    this.statusError = false;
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

  /** Saves the changes against the loaded version; returns whether they were saved. */
  async save(changes: ContractChanges): Promise<boolean> {
    const { id, contract } = this;
    if (id === null || contract === null) {
      return false;
    }
    this.saving = true;
    this.saveError = null;
    try {
      const { data, response } = await this.client.PUT(CONTRACT_PATH, {
        params: { path: { id } },
        body: { ...changes, version: contract.audit.version },
      });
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

  async cancel(): Promise<void> {
    await this.changeStatus(CANCEL_PATH);
  }

  async end(): Promise<void> {
    await this.changeStatus(END_PATH);
  }

  async reactivate(): Promise<void> {
    await this.changeStatus(REACTIVATE_PATH);
  }

  private async changeStatus(path: typeof CANCEL_PATH | typeof END_PATH | typeof REACTIVATE_PATH): Promise<void> {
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
      this.contract = data;
    } catch {
      this.statusError = true;
    } finally {
      this.statusChanging = false;
    }
  }

  private saveErrorOf(status: number): ContractSaveError {
    if (status === HTTP_CONFLICT) {
      return 'conflict';
    }
    return status === HTTP_BAD_REQUEST ? 'invalid' : 'failed';
  }
}
