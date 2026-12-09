import { makeAutoObservable, reaction } from 'mobx';

import type { AndyTenantClient, AndyPushConnector, PushConnection } from '../api';
import type { Notifier } from '../services';
import type { NotificationSettingsStore } from './NotificationSettingsStore';
import type { Translate } from './translate';

const TASK_PATH = '/tasks/{id}';
const BODY_LENGTH = 120;

/**
 * Shows a notification of the operating system for every new task, as long as Andy is open in a
 * browser. It listens to the push signals of andy-task on every page; whether it shows anything is up to the common
 * notification switch.
 */
export class TaskNotificationStore {
  private readonly client: AndyTenantClient;
  private readonly connectPush: AndyPushConnector;
  private readonly notifier: Notifier;
  private readonly settings: NotificationSettingsStore;
  private readonly translate: Translate;
  private pushConnection: PushConnection | null = null;
  private stopReaction: (() => void) | null = null;

  constructor(
    client: AndyTenantClient,
    connectPush: AndyPushConnector,
    notifier: Notifier,
    settings: NotificationSettingsStore,
    translate: Translate,
  ) {
    this.client = client;
    this.connectPush = connectPush;
    this.notifier = notifier;
    this.settings = settings;
    this.translate = translate;
    makeAutoObservable<
      TaskNotificationStore,
      'client' | 'connectPush' | 'notifier' | 'settings' | 'translate' | 'pushConnection' | 'stopReaction'
    >(this, {
      client: false,
      connectPush: false,
      notifier: false,
      settings: false,
      translate: false,
      pushConnection: false,
      stopReaction: false,
    });
  }

  /**
   * Listens to andy-task as long as the notifications are switched on; {@code onOpen} is called with the id of the task
   * when its notification is clicked.
   */
  start(onOpen: (id: string) => void): void {
    this.stopReaction ??= reaction(
      () => this.settings.active,
      (active) => {
        if (active) {
          this.pushConnection ??= this.connectPush({
            onSignal: ({ id }) => {
              if (id !== undefined) {
                void this.notify(id, onOpen);
              }
            },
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

  /** Only a new (never changed), open task is announced; later changes of it are not. */
  private async notify(id: string, onOpen: (id: string) => void): Promise<void> {
    try {
      const { data } = await this.client.GET(TASK_PATH, { params: { path: { id } } });
      if (data?.audit.version !== 0 || data.data.status !== 'OPEN') {
        return;
      }
      const { title, description, dueDate } = data.data;
      const due =
        dueDate === undefined
          ? ''
          : this.translate('notifications.taskDue', {
              date: new Date(dueDate).toLocaleString(undefined, { dateStyle: 'medium', timeStyle: 'short' }),
            });
      const body = [due, description ?? ''].filter((part) => part !== '').join(' · ');
      this.notifier.show(
        {
          title: this.translate('notifications.taskTitle', { title }),
          body: body.length > BODY_LENGTH ? `${body.slice(0, BODY_LENGTH)}…` : body,
          tag: id,
        },
        () => {
          onOpen(id);
        },
      );
    } catch {
      // The task is in the list anyway; a notification is only a hint.
    }
  }
}
