import { makeAutoObservable } from 'mobx';

import { readPreference, STORAGE_KEYS, writePreference, type Notifier, type NotifierPermission } from '../services';

const ENABLED = 'true';

/**
 * The one switch for all notifications of the operating system (new alerts, new tasks, appointments about to begin).
 * Switched on or off per device; the browser has to allow it, which only works as a reaction to a click.
 * State lives in private `_` fields; every change goes through a setter, which MobX turns into an action.
 */
export class NotificationSettingsStore {
  private _wanted = readPreference(STORAGE_KEYS.alertNotifications) === ENABLED;
  private _permission: NotifierPermission;

  private readonly notifier: Notifier;

  constructor(notifier: Notifier) {
    this.notifier = notifier;
    this._permission = notifier.permission();
    makeAutoObservable<NotificationSettingsStore, 'notifier'>(this, { notifier: false });
  }

  /** Whether the browser can show notifications at all. */
  get supported(): boolean {
    return this._permission !== 'unsupported';
  }

  /** The user refused notifications for Andy in the browser; only its site settings can change that. */
  get blocked(): boolean {
    return this._permission === 'denied';
  }

  /** Switched on on this device and allowed by the browser. */
  get active(): boolean {
    return this._wanted && this._permission === 'granted';
  }

  private set permission(permission: NotifierPermission) {
    this._permission = permission;
  }

  private set wanted(wanted: boolean) {
    this._wanted = wanted;
  }

  /** Asks the browser for its permission and switches the notifications on if it is given. */
  async enable(): Promise<void> {
    this.permission = await this.notifier.request();
    this.wanted = this._permission === 'granted';
    writePreference(STORAGE_KEYS.alertNotifications, String(this._wanted));
  }

  disable(): void {
    this.wanted = false;
    writePreference(STORAGE_KEYS.alertNotifications, String(false));
  }
}
