import { makeAutoObservable, reaction } from 'mobx';

import type { AndyTaskClient, AndyTaskPushConnector, PushConnection, TaskListItemDto } from '../api';
import type { LifeAreaStore } from './LifeAreaStore';

const DUE_PATH = '/tasks/due';

interface Range {
  from: Date;
  to: Date;
  project: string | null;
}

/**
 * The tasks that are due in the shown part of the calendar (Termine), open and done ones. The calendar tells which
 * range it shows; the store follows the shown life areas and the live updates of andy-task.
 * State lives in private `_` fields; every change goes through a setter, which MobX turns into an action.
 */
export class DueTaskStore {
  private _items: TaskListItemDto[] = [];
  private _loadError = false;

  private readonly client: AndyTaskClient;
  private readonly connectPush: AndyTaskPushConnector;
  private readonly lifeAreaStore: LifeAreaStore;
  private range: Range | null = null;
  private pushConnection: PushConnection | null = null;
  /** Only the response of the latest request is shown, e.g. after paging through months quickly. */
  private latestRequest = 0;

  constructor(client: AndyTaskClient, connectPush: AndyTaskPushConnector, lifeAreaStore: LifeAreaStore) {
    this.client = client;
    this.connectPush = connectPush;
    this.lifeAreaStore = lifeAreaStore;
    makeAutoObservable<
      DueTaskStore,
      'client' | 'connectPush' | 'lifeAreaStore' | 'range' | 'pushConnection' | 'latestRequest'
    >(this, {
      client: false,
      connectPush: false,
      lifeAreaStore: false,
      range: false,
      pushConnection: false,
      latestRequest: false,
    });
    // A calendar that is shown (connected) follows the shown areas at once; others load them when they are shown next.
    reaction(
      () => this.lifeAreaStore.query.area?.join(),
      () => {
        if (this.pushConnection !== null) {
          void this.reload();
        }
      },
    );
  }

  get items(): TaskListItemDto[] {
    return this._items;
  }

  private set items(items: TaskListItemDto[]) {
    this._items = items;
  }

  get loadError(): boolean {
    return this._loadError;
  }

  private set loadError(loadError: boolean) {
    this._loadError = loadError;
  }

  /** Loads the tasks due in [from, to), optionally of one project. */
  async load(from: Date, to: Date, project: string | null): Promise<void> {
    this.range = { from, to, project };
    await this.reload();
  }

  connect(): void {
    this.pushConnection ??= this.connectPush({
      onSignal: () => void this.reload(),
      // Signals sent while the connection was interrupted are lost, so the tasks are reloaded after a reconnect.
      onConnected: () => void this.reload(),
      onDisconnected: () => undefined,
    });
  }

  async disconnect(): Promise<void> {
    const connection = this.pushConnection;
    this.pushConnection = null;
    await connection?.close();
  }

  private async reload(): Promise<void> {
    if (this.range === null) {
      return;
    }
    const { from, to, project } = this.range;
    const request = ++this.latestRequest;
    try {
      const { data } = await this.client.GET(DUE_PATH, {
        params: {
          query: {
            from: from.toISOString(),
            to: to.toISOString(),
            ...this.lifeAreaStore.query,
            ...(project === null ? {} : { project }),
          },
        },
      });
      if (request === this.latestRequest) {
        this.loadError = data === undefined;
        this.items = data?.items ?? [];
      }
    } catch {
      if (request === this.latestRequest) {
        this.loadError = true;
      }
    }
  }
}
