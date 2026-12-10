import { makeAutoObservable } from 'mobx';

import type { AndyTenantClient, SourceCreateDto, SourceDto, SourceTestResultDto, SourceUpdateDto } from '../api';
import { redirectTo, type Redirect } from '../services';

const LIST_PATH = '/sources';
const SOURCE_PATH = '/sources/{id}';
const TEST_PATH = '/sources/{id}/test';
const CONNECT_PATH = '/sources/{id}/connect';
const HTTP_BAD_REQUEST = 400;
const HTTP_CONFLICT = 409;

export type SourceLoadState = 'idle' | 'loading' | 'loaded' | 'failed';
export type SourceError = 'invalid' | 'conflict' | 'failed';

/**
 * The sources of the member (mail, calendars, Markdown): list, change, test and connect to a provider.
 * State lives in private `_` fields; every change goes through a setter, which MobX turns into an action.
 */
export class SourceStore {
  private _items: SourceDto[] = [];
  private _loadState: SourceLoadState = 'idle';
  private _saving = false;
  private _error: SourceError | null = null;
  private _testing: string[] = [];
  private _results: Record<string, SourceTestResultDto> = {};

  private readonly client: AndyTenantClient;
  private readonly redirect: Redirect;

  constructor(client: AndyTenantClient, redirect: Redirect = redirectTo) {
    this.client = client;
    this.redirect = redirect;
    makeAutoObservable<SourceStore, 'client' | 'redirect'>(this, { client: false, redirect: false });
  }

  get items(): SourceDto[] {
    return this._items;
  }

  private set items(items: SourceDto[]) {
    this._items = items;
  }

  get loadState(): SourceLoadState {
    return this._loadState;
  }

  private set loadState(loadState: SourceLoadState) {
    this._loadState = loadState;
  }

  get saving(): boolean {
    return this._saving;
  }

  private set saving(saving: boolean) {
    this._saving = saving;
  }

  get error(): SourceError | null {
    return this._error;
  }

  private set error(error: SourceError | null) {
    this._error = error;
  }

  find(id: string): SourceDto | undefined {
    return this.items.find((item) => item.id === id);
  }

  isTesting(id: string): boolean {
    return this._testing.includes(id);
  }

  /** The answer of the last test of the source; none before a test. */
  result(id: string): SourceTestResultDto | undefined {
    return this._results[id];
  }

  private set testing(testing: string[]) {
    this._testing = testing;
  }

  private setResult(id: string, result: SourceTestResultDto) {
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

  async create(source: SourceCreateDto): Promise<boolean> {
    return this.change(async () => this.client.POST(LIST_PATH, { body: source }));
  }

  async update(id: string, source: SourceUpdateDto): Promise<boolean> {
    return this.change(async () => this.client.PUT(SOURCE_PATH, { params: { path: { id } }, body: source }));
  }

  async remove(id: string): Promise<boolean> {
    return this.change(async () => this.client.DELETE(SOURCE_PATH, { params: { path: { id } } }));
  }

  /** Logs in to the source and opens the mailbox or calendar. */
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

  /** Sends the member to the provider to allow access (Gmail, Microsoft, Google and Microsoft calendars). */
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

  private errorOf(status: number): SourceError {
    if (status === HTTP_CONFLICT) {
      return 'conflict';
    }
    return status === HTTP_BAD_REQUEST ? 'invalid' : 'failed';
  }
}
