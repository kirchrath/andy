import { makeAutoObservable, reaction } from 'mobx';

import type { AndyGraphClient, GraphDto, GraphNodeDto, NodeKindDto } from '../api';
import type { LifeAreaStore } from './LifeAreaStore';

export const GRAPH_MIN_LIMIT = 100;
export const GRAPH_MAX_LIMIT = 100_000;
export const GRAPH_DEFAULT_LIMIT = 1000;
export const NODE_KINDS: readonly NodeKindDto[] = [
  'TASK',
  'NOTE',
  'APPOINTMENT',
  'ALERT',
  'INVOICE',
  'CONTRACT',
  'SHOPPING_ITEM',
  'PROJECT',
  'TAG',
  'DAY',
];
const GRAPH_PATH = '/graph';

/**
 * The graph of andy-graph: its filters (kinds, project, tag, period, finished ones, number of nodes), the graph that
 * matches them and the selected node. The filters of the shown life areas apply as well. andy-graph has no live
 * updates; the page reloads on demand.
 * State lives in private `_` fields; every change goes through a setter, which MobX turns into an action.
 */
export class GraphStore {
  private _graph: GraphDto | null = null;
  private _loading = false;
  private _loadError = false;
  private _limit = GRAPH_DEFAULT_LIMIT;
  private _kinds: NodeKindDto[] = [...NODE_KINDS];
  private _project: string | null = null;
  private _tag: string | null = null;
  private _from = '';
  private _to = '';
  private _all = false;
  private _selectedId: string | null = null;
  private _open = false;

  private readonly client: AndyGraphClient;
  private readonly lifeAreaStore: LifeAreaStore;
  /** Only the response of the latest request is shown, e.g. after changing a filter quickly. */
  private latestRequest = 0;

  constructor(client: AndyGraphClient, lifeAreaStore: LifeAreaStore) {
    this.client = client;
    this.lifeAreaStore = lifeAreaStore;
    makeAutoObservable<GraphStore, 'client' | 'lifeAreaStore' | 'latestRequest'>(this, {
      client: false,
      lifeAreaStore: false,
      latestRequest: false,
    });
    // A graph that is shown follows the shown life areas at once.
    reaction(
      () => this.lifeAreaStore.query.area?.join(),
      () => {
        if (this._open) {
          void this.load();
        }
      },
    );
  }

  get graph(): GraphDto | null {
    return this._graph;
  }

  private set graph(graph: GraphDto | null) {
    this._graph = graph;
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

  get limit(): number {
    return this._limit;
  }

  private set limit(limit: number) {
    this._limit = limit;
  }

  get kinds(): NodeKindDto[] {
    return this._kinds;
  }

  private set kinds(kinds: NodeKindDto[]) {
    this._kinds = kinds;
  }

  get project(): string | null {
    return this._project;
  }

  private set project(project: string | null) {
    this._project = project;
  }

  get tag(): string | null {
    return this._tag;
  }

  private set tag(tag: string | null) {
    this._tag = tag;
  }

  /** First day of the period (`yyyy-mm-dd`), empty for no start. */
  get from(): string {
    return this._from;
  }

  private set from(from: string) {
    this._from = from;
  }

  /** Last day of the period (`yyyy-mm-dd`), empty for no end. */
  get to(): string {
    return this._to;
  }

  private set to(to: string) {
    this._to = to;
  }

  /** Whether finished, archived, cancelled and past elements are shown too. */
  get all(): boolean {
    return this._all;
  }

  private set all(all: boolean) {
    this._all = all;
  }

  get selectedId(): string | null {
    return this._selectedId;
  }

  private set selectedId(selectedId: string | null) {
    this._selectedId = selectedId;
  }

  private set open(open: boolean) {
    this._open = open;
  }

  /** The selected node, as long as the graph still has it. */
  get selected(): GraphNodeDto | null {
    return this._graph?.nodes.find((node) => node.id === this._selectedId) ?? null;
  }

  /** The page is shown: loads the graph and follows the shown life areas. */
  async enter(): Promise<void> {
    this.open = true;
    await this.load();
  }

  leave(): void {
    this.open = false;
  }

  select(id: string | null): void {
    this.selectedId = id;
  }

  /** Keeps the number of nodes within what andy-graph accepts. */
  async changeLimit(limit: number): Promise<void> {
    const valid = Number.isFinite(limit) ? Math.round(limit) : GRAPH_DEFAULT_LIMIT;
    const clamped = Math.min(GRAPH_MAX_LIMIT, Math.max(GRAPH_MIN_LIMIT, valid));
    if (clamped === this.limit) {
      return;
    }
    this.limit = clamped;
    await this.load();
  }

  async toggleKind(kind: NodeKindDto): Promise<void> {
    const kinds = this.kinds.includes(kind) ? this.kinds.filter((other) => other !== kind) : [...this.kinds, kind];
    this.kinds = NODE_KINDS.filter((other) => kinds.includes(other));
    await this.load();
  }

  async changeProject(project: string | null): Promise<void> {
    if (project !== this.project) {
      this.project = project;
      await this.load();
    }
  }

  async changeTag(tag: string | null): Promise<void> {
    if (tag !== this.tag) {
      this.tag = tag;
      await this.load();
    }
  }

  async changePeriod(from: string, to: string): Promise<void> {
    if (from !== this.from || to !== this.to) {
      this.from = from;
      this.to = to;
      await this.load();
    }
  }

  async changeAll(all: boolean): Promise<void> {
    if (all !== this.all) {
      this.all = all;
      await this.load();
    }
  }

  /** Limits the graph to what the node stands for: a tag, a day or a project. */
  async filterBy(node: GraphNodeDto): Promise<void> {
    if (node.kind === 'TAG') {
      await this.changeTag(node.label);
    } else if (node.kind === 'DAY' && node.date !== undefined) {
      await this.changePeriod(node.date, node.date);
    } else if (node.kind === 'PROJECT') {
      await this.changeProject(node.id);
    }
  }

  async load(): Promise<void> {
    const request = ++this.latestRequest;
    const area = this.lifeAreaStore.query;
    const query = {
      limit: this.limit,
      all: this.all,
      ...area,
      ...(this.kinds.length === NODE_KINDS.length || this.kinds.length === 0 ? {} : { kind: this.kinds }),
      ...(this.project === null ? {} : { project: this.project }),
      ...(this.tag === null ? {} : { tag: this.tag }),
      ...(this.from === '' ? {} : { from: this.from }),
      ...(this.to === '' ? {} : { to: this.to }),
    };
    this.loading = true;
    try {
      const { data } = await this.client.GET(GRAPH_PATH, { params: { query } });
      if (request !== this.latestRequest) {
        return;
      }
      if (data === undefined) {
        this.loadError = true;
        return;
      }
      this.loadError = false;
      this.graph = data;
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
}
