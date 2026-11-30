import { makeAutoObservable } from 'mobx';

import type {
  AiSettingDataDto,
  AiSettingListItemDto,
  AndyCoreClient,
  AndyMailClient,
  LifeAreaDto,
  MailAccountSettingDataDto,
  MailAccountSettingListItemDto,
  MailDirectorySettingDataDto,
  MailDirectorySettingListItemDto,
} from '../api';
import type { ShellBridge } from '../services';

const AI_PATH = '/settings/ai';
const AI_AREA_PATH = '/settings/ai/{area}';
const AI_TEST_PATH = '/settings/ai/{area}/test';
const MAIL_PATH = '/settings/mail';
const ACCOUNT_PATH = '/settings/mail/accounts/{name}';
const ACCOUNT_TEST_PATH = '/settings/mail/accounts/{name}/test';
const DIRECTORY_PATH = '/settings/mail/directories/{name}';
const SECRET_PATH = '/settings/secrets/{name}';
const CORE = 'core';
const MAIL = 'mail';
const AI_SECRET_PREFIX = 'ai.';
const MAIL_SECRET_PREFIX = 'mail.';

export interface TestResult {
  ok: boolean;
  message: string;
}

/**
 * The settings of the local edition: the AI provider of each life area and the email accounts and directories. Secrets (API
 * keys, passwords) are handed to the shell, which keeps them in the key chain; without shell (browser) they go to the service
 * directly and are kept there until it stops.
 * State lives in private `_` fields; every change goes through a setter, which MobX turns into an action.
 */
export class SettingsStore {
  private _aiItems: AiSettingListItemDto[] = [];
  private _accounts: MailAccountSettingListItemDto[] = [];
  private _directories: MailDirectorySettingListItemDto[] = [];
  private _loading = false;
  private _loadError = false;
  private _actionError = false;
  private _testResults: Record<string, TestResult> = {};

  private readonly andyCoreClient: AndyCoreClient;
  private readonly andyMailClient: AndyMailClient;
  private readonly shell: ShellBridge | undefined;

  constructor(andyCoreClient: AndyCoreClient, andyMailClient: AndyMailClient, shell?: ShellBridge) {
    this.andyCoreClient = andyCoreClient;
    this.andyMailClient = andyMailClient;
    this.shell = shell;
    makeAutoObservable<SettingsStore, 'andyCoreClient' | 'andyMailClient' | 'shell'>(this, {
      andyCoreClient: false,
      andyMailClient: false,
      shell: false,
    });
  }

  get aiItems(): AiSettingListItemDto[] {
    return this._aiItems;
  }

  private set aiItems(items: AiSettingListItemDto[]) {
    this._aiItems = items;
  }

  get accounts(): MailAccountSettingListItemDto[] {
    return this._accounts;
  }

  private set accounts(accounts: MailAccountSettingListItemDto[]) {
    this._accounts = accounts;
  }

  get directories(): MailDirectorySettingListItemDto[] {
    return this._directories;
  }

  private set directories(directories: MailDirectorySettingListItemDto[]) {
    this._directories = directories;
  }

  get loading(): boolean {
    return this._loading;
  }

  private set loading(loading: boolean) {
    this._loading = loading;
  }

  get loadError(): boolean {
    return this._loadError;
  }

  private set loadError(loadError: boolean) {
    this._loadError = loadError;
  }

  get actionError(): boolean {
    return this._actionError;
  }

  private set actionError(actionError: boolean) {
    this._actionError = actionError;
  }

  /** The result of the last test of a setting, by key: `ai.<AREA>` or `mail.<account>`. */
  get testResults(): Record<string, TestResult> {
    return this._testResults;
  }

  private setTestResult(key: string, result: TestResult): void {
    this._testResults = { ...this._testResults, [key]: result };
  }

  /** Whether an area has no AI provider yet, so its inputs cannot be analyzed. */
  get aiMissing(): boolean {
    return this._aiItems.some((item) => item.data === undefined);
  }

  async load(): Promise<void> {
    this.loading = true;
    try {
      const [ai, mail] = await Promise.all([this.andyCoreClient.GET(AI_PATH), this.andyMailClient.GET(MAIL_PATH)]);
      this.loadError = ai.data === undefined || mail.data === undefined;
      this.aiItems = ai.data?.items ?? this._aiItems;
      this.accounts = mail.data?.accounts ?? this._accounts;
      this.directories = mail.data?.directories ?? this._directories;
    } catch {
      this.loadError = true;
    } finally {
      this.loading = false;
    }
  }

  /** Saves the provider of an area; a given API key is handed over too. */
  async saveAi(area: LifeAreaDto, data: AiSettingDataDto, apiKey: string): Promise<boolean> {
    return this.act(async () => {
      const { response } = await this.andyCoreClient.PUT(AI_AREA_PATH, { params: { path: { area } }, body: data });
      return response.ok && (await this.storeSecret(CORE, `${AI_SECRET_PREFIX}${area}`, apiKey));
    });
  }

  async testAi(area: LifeAreaDto): Promise<void> {
    const key = `${AI_SECRET_PREFIX}${area}`;
    try {
      const { data } = await this.andyCoreClient.POST(AI_TEST_PATH, { params: { path: { area } } });
      this.setTestResult(key, data ?? { ok: false, message: '' });
    } catch {
      this.setTestResult(key, { ok: false, message: '' });
    }
  }

  async saveAccount(name: string, data: MailAccountSettingDataDto, password: string): Promise<boolean> {
    return this.act(async () => {
      const { response } = await this.andyMailClient.PUT(ACCOUNT_PATH, { params: { path: { name } }, body: data });
      return response.ok && (await this.storeSecret(MAIL, `${MAIL_SECRET_PREFIX}${name}`, password));
    });
  }

  async deleteAccount(name: string): Promise<boolean> {
    return this.act(async () => {
      const { response } = await this.andyMailClient.DELETE(ACCOUNT_PATH, { params: { path: { name } } });
      return response.ok;
    });
  }

  async testAccount(name: string): Promise<void> {
    const key = `${MAIL_SECRET_PREFIX}${name}`;
    try {
      const { data } = await this.andyMailClient.POST(ACCOUNT_TEST_PATH, { params: { path: { name } } });
      this.setTestResult(key, data ?? { ok: false, message: '' });
    } catch {
      this.setTestResult(key, { ok: false, message: '' });
    }
  }

  async saveDirectory(name: string, data: MailDirectorySettingDataDto): Promise<boolean> {
    return this.act(async () => {
      const { response } = await this.andyMailClient.PUT(DIRECTORY_PATH, { params: { path: { name } }, body: data });
      return response.ok;
    });
  }

  async deleteDirectory(name: string): Promise<boolean> {
    return this.act(async () => {
      const { response } = await this.andyMailClient.DELETE(DIRECTORY_PATH, { params: { path: { name } } });
      return response.ok;
    });
  }

  /** Runs a change, reloads the settings after it and tells whether it worked. */
  private async act(change: () => Promise<boolean>): Promise<boolean> {
    this.actionError = false;
    let worked: boolean;
    try {
      worked = await change();
    } catch {
      worked = false;
    }
    this.actionError = !worked;
    await this.load();
    return worked;
  }

  /** An empty secret means "unchanged": nothing is handed over. */
  private async storeSecret(service: string, name: string, value: string): Promise<boolean> {
    if (value === '') {
      return true;
    }
    if (this.shell !== undefined) {
      await this.shell.saveSecret(service, name, value);
      return true;
    }
    const init = { params: { path: { name } }, body: { value } };
    const { response } =
      service === CORE
        ? await this.andyCoreClient.PUT(SECRET_PATH, init)
        : await this.andyMailClient.PUT(SECRET_PATH, init);
    return response.ok;
  }
}
