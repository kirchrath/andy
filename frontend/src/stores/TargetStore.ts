import { makeAutoObservable } from 'mobx';

import type { AndyTenantClient, TargetCreateDto, TargetDto, TargetTestResultDto, TargetUpdateDto } from '../api';
import { redirectTo, type Redirect } from '../services';

const LIST_PATH = '/targets';
const SOURCE_PATH = '/targets/{id}';
const TEST_PATH = '/targets/{id}/test';
const CONNECT_PATH = '/targets/{id}/connect';
const HTTP_BAD_REQUEST = 400;
const HTTP_CONFLICT = 409;

export type TargetLoadState = 'idle' | 'loading' | 'loaded' | 'failed';
export type TargetError = 'invalid' | 'conflict' | 'failed';

/**
 * The targets of the member (calendars, task lists, Markdown): list, change, test and connect to a provider.
 * State lives in private `_` fields; every change goes through a setter, which MobX turns into an action.
 */
export class TargetStore {
  private _items: TargetDto[] = [];
  private _loadState: TargetLoadState = 'idle';
  private _saving = false;
  private _error: TargetError | null = null;
  private _testing: string[] = [];
  private _results: Record<string, TargetTestResultDto> = {};

  private readonly client: AndyTenantClient;
  private readonly redirect: Redirect;

  constructor(client: AndyTenantClient, redirect: Redirect = redirectTo) {
    this.client = client;
    this.redirect = redirect;
    makeAutoObservable<TargetStore, 'client' | 'redirect'>(this, { client: false, redirect: false });
  }

  get items(): TargetDto[] {
    return this._items;
  }

  private set items(items: TargetDto[]) {
    this._items = items;
  }

  get loadState(): TargetLoadState {
    return this._loadState;
  }

  private set loadState(loadState: TargetLoadState) {
    this._loadState = loadState;
  }

  get saving(): boolean {
    return this._saving;
  }

  private set saving(saving: boolean) {
    this._saving = saving;
  }

  get error(): TargetError | null {
    return this._error;
  }

  private set error(error: TargetError | null) {
    this._error = error;
  }

  find(id: string): TargetDto | undefined {
    return this.items.find((item) => item.id === id);
  }

  isTesting(id: string): boolean {
    return this._testing.includes(id);
  }

  /** The answer of the last test of the target; none before a test. */
  result(id: string): TargetTestResultDto | undefined {
    return this._results[id];
  }

  private set testing(testing: string[]) {
    this._testing = testing;
  }

  private setResult(id: string, result: TargetTestResultDto) {
    this._results = { ...this._results, [id]: result };
  }

  clearError(): void {
    this.error = null;
  }

  async load(): Promise<void> {
    this.loadState = 'loading';
    try {
      const { data } = await this.client.GET(LIST_PATH);
      if (data === undefined) {
        this.loadState = 'failed';
        return;
      }
      this.items = data.items;
      this.loadState = 'loaded';
    } catch {
      this.loadState = 'failed';
    }
  }

  async create(target: TargetCreateDto): Promise<boolean> {
    return this.change(async () => this.client.POST(LIST_PATH, { body: target }));
  }

  async update(id: string, target: TargetUpdateDto): Promise<boolean> {
    return this.change(async () => this.client.PUT(SOURCE_PATH, { params: { path: { id } }, body: target }));
  }

  async remove(id: string): Promise<boolean> {
    return this.change(async () => this.client.DELETE(SOURCE_PATH, { params: { path: { id } } }));
  }

  /** Writes nothing; logs in to the target and checks that it can be reached. */
  async test(id: string): Promise<void> {
    this.testing = [...this._testing, id];
    try {
      const { data } = await this.client.POST(TEST_PATH, { params: { path: { id } } });
      this.setResult(id, data ?? { success: false });
    } catch {
      this.setResult(id, { success: false });
    } finally {
      this.testing = this._testing.filter((testing) => testing !== id);
    }
  }

  /** Sends the member to the provider to allow access (Google Calendar and Google Tasks). */
  async connect(id: string): Promise<void> {
    this.error = null;
    try {
      const { data } = await this.client.POST(CONNECT_PATH, { params: { path: { id } } });
      if (data === undefined) {
        this.error = 'failed';
        return;
      }
      this.redirect(data.url);
    } catch {
      this.error = 'failed';
    }
  }

  private async change(request: () => Promise<{ response: Response }>): Promise<boolean> {
    this.saving = true;
    this.error = null;
    try {
      const { response } = await request();
      if (!response.ok) {
        this.error = this.errorOf(response.status);
        return false;
      }
    } catch {
      this.error = 'failed';
      return false;
    } finally {
      this.saving = false;
    }
    await this.load();
    return true;
  }

  private errorOf(status: number): TargetError {
    if (status === HTTP_CONFLICT) {
      return 'conflict';
    }
    return status === HTTP_BAD_REQUEST ? 'invalid' : 'failed';
  }
}
