import { makeAutoObservable } from 'mobx';

import type { AndyAlertClient, AndyAlertPushConnector, PushConnection } from '../api';
import type { Notifier } from '../services';
import type { LifeAreaStore } from './LifeAreaStore';
import type { NotificationSettingsStore } from './NotificationSettingsStore';

const ALERT_PATH = '/alerts/{id}';
const BODY_LENGTH = 120;

/**
 * Shows a notification of the operating system for every new alert in a shown life area, as long as Andy is open in a
 * browser. It listens to the push signals of andy-alert on every page; whether it shows anything is up to the common
 * notification switch.
 */
export class AlertNotificationStore {
  private readonly client: AndyAlertClient;
  private readonly connectPush: AndyAlertPushConnector;
  private readonly lifeAreaStore: LifeAreaStore;
  private readonly notifier: Notifier;
  private readonly settings: NotificationSettingsStore;
  private pushConnection: PushConnection | null = null;

  constructor(
    client: AndyAlertClient,
    connectPush: AndyAlertPushConnector,
    lifeAreaStore: LifeAreaStore,
    notifier: Notifier,
    settings: NotificationSettingsStore,
  ) {
    this.client = client;
    this.connectPush = connectPush;
    this.lifeAreaStore = lifeAreaStore;
    this.notifier = notifier;
    this.settings = settings;
    makeAutoObservable<
      AlertNotificationStore,
      'client' | 'connectPush' | 'lifeAreaStore' | 'notifier' | 'settings' | 'pushConnection'
    >(this, {
      client: false,
      connectPush: false,
      lifeAreaStore: false,
      notifier: false,
      settings: false,
      pushConnection: false,
    });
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
    if (!this.settings.active) {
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
