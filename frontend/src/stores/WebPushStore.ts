import { makeAutoObservable } from 'mobx';

import type { AndyTenantClient } from '../api';
import type { Notifier, WebPushBrowser } from '../services';

const KEY_PATH = '/web-push/key';
const SUBSCRIPTION_PATH = '/web-push/subscription';

/**
 * Notifications that reach this device while Andy is closed (Web Push). Only offered where the browser can do it and the
 * service of the server edition has a key for it; the local edition has none.
 * State lives in private `_` fields; every change goes through a setter, which MobX turns into an action.
 */
export class WebPushStore {
  private _available = false;
  private _subscribed = false;
  private _busy = false;
  private _failed = false;

  private readonly client: AndyTenantClient;
  private readonly browser: WebPushBrowser;
  private readonly notifier: Notifier;

  constructor(client: AndyTenantClient, browser: WebPushBrowser, notifier: Notifier) {
    this.client = client;
    this.browser = browser;
    this.notifier = notifier;
    makeAutoObservable<WebPushStore, 'client' | 'browser' | 'notifier'>(this, {
      client: false,
      browser: false,
      notifier: false,
    });
  }

  /** The browser and the server can do it. */
  get available(): boolean {
    return this._available;
  }

  private set available(available: boolean) {
    this._available = available;
  }

  /** This browser is subscribed. */
  get subscribed(): boolean {
    return this._subscribed;
  }

  private set subscribed(subscribed: boolean) {
    this._subscribed = subscribed;
  }

  get busy(): boolean {
    return this._busy;
  }

  private set busy(busy: boolean) {
    this._busy = busy;
  }

  /** The last switch did not work. */
  get failed(): boolean {
    return this._failed;
  }

  private set failed(failed: boolean) {
    this._failed = failed;
  }

  /** Finds out whether Web Push is offered and whether this browser is subscribed already. */
  async load(): Promise<void> {
    if (!this.browser.supported()) {
      return;
    }
    try {
      const { data } = await this.client.GET(KEY_PATH);
      this.available = data !== undefined;
      this.subscribed = this.available && (await this.browser.current()) !== null;
    } catch {
      this.available = false;
    }
  }

  async enable(): Promise<void> {
    this.busy = true;
    this.failed = false;
    try {
      this.subscribed = (await this.notifier.request()) === 'granted' && (await this.subscribe());
    } catch {
      this.failed = true;
    } finally {
      this.busy = false;
    }
  }

  async disable(): Promise<void> {
    this.busy = true;
    this.failed = false;
    try {
      const endpoint = await this.browser.unsubscribe();
      if (endpoint !== null) {
        await this.client.DELETE(SUBSCRIPTION_PATH, { params: { query: { endpoint } } });
      }
      this.subscribed = false;
    } catch {
      this.failed = true;
    } finally {
      this.busy = false;
    }
  }

  private async subscribe(): Promise<boolean> {
    const { data } = await this.client.GET(KEY_PATH);
    if (data === undefined) {
      return false;
    }
    const subscription = await this.browser.subscribe(data.publicKey);
    const { response } = await this.client.PUT(SUBSCRIPTION_PATH, { body: subscription });
    return response.ok;
  }
}
