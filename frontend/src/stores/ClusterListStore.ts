import { makeAutoObservable } from 'mobx';

import type { AndyKafkaClient, ClusterDto } from '../api';
import type { LifeAreaStore } from './LifeAreaStore';

const LIST_PATH = '/clusters';
const ENABLED_PATH = '/clusters/{name}/enabled';

/**
 * The foreign Kafka clusters that andy-kafka reads and whether each is switched on. andy-kafka has no live updates, so
 * the page reloads the list now and then.
 * State lives in private `_` fields; every change goes through a setter, which MobX turns into an action.
 */
export class ClusterListStore {
  private _items: ClusterDto[] = [];
  private _loading = false;
  private _loadError = false;
  private _actionError = false;

  private readonly client: AndyKafkaClient;
  private readonly lifeAreaStore: LifeAreaStore;
  /** Only the response of the latest request is shown, e.g. after a switch while the list reloads. */
  private latestRequest = 0;

  constructor(client: AndyKafkaClient, lifeAreaStore: LifeAreaStore) {
    this.client = client;
    this.lifeAreaStore = lifeAreaStore;
    makeAutoObservable<ClusterListStore, 'client' | 'lifeAreaStore' | 'latestRequest'>(this, {
      client: false,
      lifeAreaStore: false,
      latestRequest: false,
    });
  }

  /** The clusters of the shown life areas. */
  get items(): ClusterDto[] {
    const areas = this.lifeAreaStore.query.area ?? this.lifeAreaStore.visibleAreas;
    return this._items.filter((cluster) => areas.includes(cluster.area));
  }

  private set items(items: ClusterDto[]) {
    this._items = items;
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

  async load(): Promise<void> {
    const request = ++this.latestRequest;
    this.loading = true;
    try {
      const { data } = await this.client.GET(LIST_PATH);
      if (request !== this.latestRequest) {
        return;
      }
      this.loadError = data === undefined;
      this.items = data?.items ?? this._items;
    } catch {
      if (request === this.latestRequest) {
        this.loadError = true;
      }
    } finally {
      if (request === this.latestRequest) {
        this.loading = false;
      }
    }
  }

  /** Switches the reading of a cluster on or off; the answer replaces the cluster in the list. */
  async changeEnabled(name: string, enabled: boolean): Promise<void> {
    this.actionError = false;
    try {
      const { data } = await this.client.PUT(ENABLED_PATH, { params: { path: { name } }, body: { enabled } });
      if (data === undefined) {
        this.actionError = true;
        return;
      }
      this.latestRequest++;
      this.items = this._items.map((cluster) => (cluster.name === name ? data : cluster));
    } catch {
      this.actionError = true;
    }
  }
}
