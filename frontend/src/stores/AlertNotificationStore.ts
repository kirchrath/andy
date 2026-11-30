import { makeAutoObservable } from 'mobx';

import type { AndyAlertClient, AndyAlertPushConnector, PushConnection } from '../api';
import { readPreference, STORAGE_KEYS, writePreference, type Notifier, type NotifierPermission } from '../services';
import type { LifeAreaStore } from './LifeAreaStore';

const ALERT_PATH = '/alerts/{id}';
const ENABLED = 'true';
const BODY_LENGTH = 120;

/**
 * Shows a notification of the operating system for every new alert in a shown life area, as long as Andy is open in a
 * browser. It listens to the push signals of andy-alert on every page. Switched on or off per device; the browser has
 * to allow it, which only works as a reaction to a click.
 * State lives in private `_` fields; every change goes through a setter, which MobX turns into an action.
 */
export class AlertNotificationStore {
  private _wanted = readPreference(STORAGE_KEYS.alertNotifications) === ENABLED;
  private _permission: NotifierPermission;

  private readonly client: AndyAlertClient;
  private readonly connectPush: AndyAlertPushConnector;
  private readonly lifeAreaStore: LifeAreaStore;
  private readonly notifier: Notifier;
  private pushConnection: PushConnection | null = null;

  constructor(
    client: AndyAlertClient,
    connectPush: AndyAlertPushConnector,
    lifeAreaStore: LifeAreaStore,
    notifier: Notifier,
  ) {
    this.client = client;
    this.connectPush = connectPush;
    this.lifeAreaStore = lifeAreaStore;
    this.notifier = notifier;
    this._permission = notifier.permission();
    makeAutoObservable<
      AlertNotificationStore,
      'client' | 'connectPush' | 'lifeAreaStore' | 'notifier' | 'pushConnection'
    >(this, { client: false, connectPush: false, lifeAreaStore: false, notifier: false, pushConnection: false });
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

  /** Starts listening; {@code onOpen} is called with the id of the alert when its notification is clicked. */
  start(onOpen: (id: string) => void): void {
    this.pushConnection ??= this.connectPush({
      onSignal: ({ id }) => void this.notify(id, onOpen),
      onConnected: () => undefined,
      onDisconnected: () => undefined,
    });
  }

  async stop(): Promise<void> {
    const connection = this.pushConnection;
    this.pushConnection = null;
    await connection?.close();
  }

  /** Only a new (never changed), open alert of a shown area is announced; later changes of it are not. */
  private async notify(id: string, onOpen: (id: string) => void): Promise<void> {
    if (!this.active) {
      return;
    }
    try {
      const { data } = await this.client.GET(ALERT_PATH, { params: { path: { id } } });
      if (data?.audit.version !== 0 || data.data.status !== 'OPEN' || !this.lifeAreaStore.isVisible(data.data.area)) {
        return;
      }
      const { title, message, affectedSystem } = data.data;
      const body = `${affectedSystem === undefined ? '' : `${affectedSystem} · `}${message}`;
      this.notifier.show(
        { title, body: body.length > BODY_LENGTH ? `${body.slice(0, BODY_LENGTH)}…` : body, tag: id },
        () => {
          onOpen(id);
        },
      );
    } catch {
      // The alert is in the list anyway; a notification is only a hint.
    }
  }
}
