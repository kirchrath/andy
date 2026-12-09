import { makeAutoObservable } from 'mobx';

import type { AiSettingDto, AiSettingUpdateDto, AiTestResultDto, AndyTenantClient } from '../api';

const SETTING_PATH = '/settings/ai';
const TEST_PATH = '/settings/ai/test';
const HTTP_BAD_REQUEST = 400;
const HTTP_FORBIDDEN = 403;
const HTTP_NOT_FOUND = 404;

export type AiLoadState = 'idle' | 'loading' | 'loaded' | 'failed' | 'forbidden';
export type AiSaveError = 'invalid' | 'forbidden' | 'failed';

/**
 * The AI setting of the tenant (owners only): loading, saving and testing the connection.
 * State lives in private `_` fields; every change goes through a setter, which MobX turns into an action.
 */
export class AiSettingStore {
  private _setting: AiSettingDto | null = null;
  private _loadState: AiLoadState = 'idle';
  private _saving = false;
  private _saveError: AiSaveError | null = null;
  private _testing = false;
  private _testResult: AiTestResultDto | null = null;

  private readonly client: AndyTenantClient;

  constructor(client: AndyTenantClient) {
    this.client = client;
    makeAutoObservable<AiSettingStore, 'client'>(this, { client: false });
  }

  /** `null` as long as nothing is configured. */
  get setting(): AiSettingDto | null {
    return this._setting;
  }

  private set setting(setting: AiSettingDto | null) {
    this._setting = setting;
  }

  get loadState(): AiLoadState {
    return this._loadState;
  }

  private set loadState(loadState: AiLoadState) {
    this._loadState = loadState;
  }

  get saving(): boolean {
    return this._saving;
  }

  private set saving(saving: boolean) {
    this._saving = saving;
  }

  get saveError(): AiSaveError | null {
    return this._saveError;
  }

  private set saveError(saveError: AiSaveError | null) {
    this._saveError = saveError;
  }

  get testing(): boolean {
    return this._testing;
  }

  private set testing(testing: boolean) {
    this._testing = testing;
  }

  /** The answer of the last test; `null` before a test and after a failed request. */
  get testResult(): AiTestResultDto | null {
    return this._testResult;
  }

  private set testResult(testResult: AiTestResultDto | null) {
    this._testResult = testResult;
  }

  async load(): Promise<void> {
    this.loadState = 'loading';
    try {
      const { data, response } = await this.client.GET(SETTING_PATH);
      if (data !== undefined) {
        this.setting = data;
        this.loadState = 'loaded';
      } else if (response.status === HTTP_NOT_FOUND) {
        this.setting = null;
        this.loadState = 'loaded';
      } else {
        this.loadState = response.status === HTTP_FORBIDDEN ? 'forbidden' : 'failed';
      }
    } catch {
      this.loadState = 'failed';
    }
  }

  /** Saves the setting; without `apiKey` the stored key is kept. Returns whether it was saved. */
  async save(update: AiSettingUpdateDto): Promise<boolean> {
    this.saving = true;
    this.saveError = null;
    this.testResult = null;
    try {
      const { data, response } = await this.client.PUT(SETTING_PATH, { body: update });
      if (data === undefined) {
        this.saveError = this.saveErrorOf(response.status);
        return false;
      }
      this.setting = data;
      return true;
    } catch {
      this.saveError = 'failed';
      return false;
    } finally {
      this.saving = false;
    }
  }

  /** Asks the provider something small with the saved setting. */
  async test(): Promise<void> {
    this.testing = true;
    this.testResult = null;
    this.saveError = null;
    try {
      const { data, response } = await this.client.POST(TEST_PATH);
      if (data === undefined) {
        this.saveError = this.saveErrorOf(response.status);
        return;
      }
      this.testResult = data;
    } catch {
      this.saveError = 'failed';
    } finally {
      this.testing = false;
    }
  }

  private saveErrorOf(status: number): AiSaveError {
    if (status === HTTP_BAD_REQUEST) {
      return 'invalid';
    }
    return status === HTTP_FORBIDDEN ? 'forbidden' : 'failed';
  }
}
