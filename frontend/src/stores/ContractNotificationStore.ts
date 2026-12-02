import { makeAutoObservable, reaction } from 'mobx';

import type { AndyContractClient, AndyContractPushConnector, PushConnection } from '../api';
import type { Notifier } from '../services';
import type { LifeAreaStore } from './LifeAreaStore';
import type { NotificationSettingsStore } from './NotificationSettingsStore';
import type { Translate } from './translate';

const CONTRACT_PATH = '/contracts/{id}';
const BODY_LENGTH = 120;

/**
 * Shows a notification of the operating system for every new contract in a shown life area, as long as Andy is open in a
 * browser. It listens to the push signals of andy-contract on every page; whether it shows anything is up to the common
 * notification switch.
 */
export class ContractNotificationStore {
  private readonly client: AndyContractClient;
  private readonly connectPush: AndyContractPushConnector;
  private readonly lifeAreaStore: LifeAreaStore;
  private readonly notifier: Notifier;
  private readonly settings: NotificationSettingsStore;
  private readonly translate: Translate;
  private pushConnection: PushConnection | null = null;
  private stopReaction: (() => void) | null = null;

  constructor(
    client: AndyContractClient,
    connectPush: AndyContractPushConnector,
    lifeAreaStore: LifeAreaStore,
    notifier: Notifier,
    settings: NotificationSettingsStore,
    translate: Translate,
  ) {
    this.client = client;
    this.connectPush = connectPush;
    this.lifeAreaStore = lifeAreaStore;
    this.notifier = notifier;
    this.settings = settings;
    this.translate = translate;
    makeAutoObservable<
      ContractNotificationStore,
      | 'client'
      | 'connectPush'
      | 'lifeAreaStore'
      | 'notifier'
      | 'settings'
      | 'translate'
      | 'pushConnection'
      | 'stopReaction'
    >(this, {
      client: false,
      connectPush: false,
      lifeAreaStore: false,
      notifier: false,
      settings: false,
      translate: false,
      pushConnection: false,
      stopReaction: false,
    });
  }

  /**
   * Listens to andy-contract as long as the notifications are switched on; {@code onOpen} is called with the id of the contract
   * when its notification is clicked.
   */
  start(onOpen: (id: string) => void): void {
    this.stopReaction ??= reaction(
      () => this.settings.active,
      (active) => {
        if (active) {
          this.pushConnection ??= this.connectPush({
            onSignal: ({ id }) => void this.notify(id, onOpen),
            onConnected: () => undefined,
            onDisconnected: () => undefined,
          });
        } else {
          void this.close();
        }
      },
      { fireImmediately: true },
    );
  }

  async stop(): Promise<void> {
    this.stopReaction?.();
    this.stopReaction = null;
    await this.close();
  }

  private async close(): Promise<void> {
    const connection = this.pushConnection;
    this.pushConnection = null;
    await connection?.close();
  }

  /** Only a new (never changed), open contract of a shown area is announced; later changes of it are not. */
  private async notify(id: string, onOpen: (id: string) => void): Promise<void> {
    try {
      const { data } = await this.client.GET(CONTRACT_PATH, { params: { path: { id } } });
      if (data?.audit.version !== 0 || data.data.status !== 'ACTIVE' || !this.lifeAreaStore.isVisible(data.data.area)) {
        return;
      }
      const { counterparty, title, description, cancellationDeadline } = data.data;
      const due =
        cancellationDeadline === undefined
          ? ''
          : this.translate('notifications.contractDeadline', {
              date: new Date(cancellationDeadline).toLocaleString(undefined, {
                dateStyle: 'medium',
                timeStyle: 'short',
              }),
            });
      const body = [due, description ?? ''].filter((part) => part !== '').join(' · ');
      this.notifier.show(
        {
          title: this.translate('notifications.contractTitle', { counterparty, title }),
          body: body.length > BODY_LENGTH ? `${body.slice(0, BODY_LENGTH)}…` : body,
          tag: id,
        },
        () => {
          onOpen(id);
        },
      );
    } catch {
      // The contract is in the list anyway; a notification is only a hint.
    }
  }
}
