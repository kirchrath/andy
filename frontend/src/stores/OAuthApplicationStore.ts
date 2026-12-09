import { makeAutoObservable } from 'mobx';

import type { AndyTenantClient, OAuthApplicationDto, OAuthApplicationUpdateDto, OAuthProviderDto } from '../api';

const LIST_PATH = '/settings/oauth';
const PROVIDER_PATH = '/settings/oauth/{provider}';
const HTTP_BAD_REQUEST = 400;
const HTTP_FORBIDDEN = 403;

function sameProvider(application: OAuthApplicationDto, provider: OAuthProviderDto): boolean {
  return (application.provider as string) === (provider as string);
}

export type OAuthLoadState = 'idle' | 'loading' | 'loaded' | 'failed' | 'forbidden';
export type OAuthSaveError = 'invalid' | 'forbidden' | 'failed';

/**
 * The OAuth applications of the tenant at the providers (owners only): loading, saving and removing them.
 * State lives in private `_` fields; every change goes through a setter, which MobX turns into an action.
 */
export class OAuthApplicationStore {
  private _applications: OAuthApplicationDto[] = [];
  private _loadState: OAuthLoadState = 'idle';
  private _saving = false;
  private _saveError: OAuthSaveError | null = null;

  private readonly client: AndyTenantClient;

  constructor(client: AndyTenantClient) {
    this.client = client;
    makeAutoObservable<OAuthApplicationStore, 'client'>(this, { client: false });
  }

  get applications(): OAuthApplicationDto[] {
    return this._applications;
  }

  private set applications(applications: OAuthApplicationDto[]) {
    this._applications = applications;
  }

  get loadState(): OAuthLoadState {
    return this._loadState;
  }

  private set loadState(loadState: OAuthLoadState) {
    this._loadState = loadState;
  }

  get saving(): boolean {
    return this._saving;
  }

  private set saving(saving: boolean) {
    this._saving = saving;
  }

  get saveError(): OAuthSaveError | null {
    return this._saveError;
  }

  private set saveError(saveError: OAuthSaveError | null) {
    this._saveError = saveError;
  }

  /** The application at the provider; `undefined` as long as the tenant has none. */
  applicationOf(provider: OAuthProviderDto): OAuthApplicationDto | undefined {
    return this.applications.find((application) => sameProvider(application, provider));
  }

  async load(): Promise<void> {
    this.loadState = 'loading';
    try {
      const { data, response } = await this.client.GET(LIST_PATH);
      if (data !== undefined) {
        this.applications = data.items;
        this.loadState = 'loaded';
      } else {
        this.loadState = response.status === HTTP_FORBIDDEN ? 'forbidden' : 'failed';
      }
    } catch {
      this.loadState = 'failed';
    }
  }

  /** Saves the application; without `clientSecret` the stored secret is kept. Returns whether it was saved. */
  async save(provider: OAuthProviderDto, update: OAuthApplicationUpdateDto): Promise<boolean> {
    this.saving = true;
    this.saveError = null;
    try {
      const { data, response } = await this.client.PUT(PROVIDER_PATH, { params: { path: { provider } }, body: update });
      if (data === undefined) {
        this.saveError = this.saveErrorOf(response.status);
        return false;
      }
      this.applications = [...this.applications.filter((application) => !sameProvider(application, provider)), data];
      return true;
    } catch {
      this.saveError = 'failed';
      return false;
    } finally {
      this.saving = false;
    }
  }

  /** Removes the application of the provider; returns whether it was removed. */
  async remove(provider: OAuthProviderDto): Promise<boolean> {
    this.saving = true;
    this.saveError = null;
    try {
      const { response } = await this.client.DELETE(PROVIDER_PATH, { params: { path: { provider } } });
      if (!response.ok) {
        this.saveError = this.saveErrorOf(response.status);
        return false;
      }
      this.applications = this.applications.filter((application) => !sameProvider(application, provider));
      return true;
    } catch {
      this.saveError = 'failed';
      return false;
    } finally {
      this.saving = false;
    }
  }

  private saveErrorOf(status: number): OAuthSaveError {
    if (status === HTTP_BAD_REQUEST) {
      return 'invalid';
    }
    return status === HTTP_FORBIDDEN ? 'forbidden' : 'failed';
  }
}
