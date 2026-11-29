import { makeAutoObservable } from 'mobx';

import type {
  LifeAreaDto,
  AndyProjectClient,
  AndyProjectPushConnector,
  ProjectListItemDto,
  PushConnection,
} from '../api';

const LIST_PATH = '/projects';
/** Largest page andy-project returns; more projects than that are not offered for selection. */
const CATALOG_SIZE = 100;

/**
 * All projects (except rejected ones) as lookup for selections and project marks. Loaded when the app is shown and
 * kept up to date by push signals.
 * State lives in private `_` fields; every change goes through a setter, which MobX turns into an action.
 */
export class ProjectCatalogStore {
  private _projects: ProjectListItemDto[] = [];

  private readonly client: AndyProjectClient;
  private readonly connectPush: AndyProjectPushConnector;
  private pushConnection: PushConnection | null = null;

  constructor(client: AndyProjectClient, connectPush: AndyProjectPushConnector) {
    this.client = client;
    this.connectPush = connectPush;
    makeAutoObservable<ProjectCatalogStore, 'client' | 'connectPush' | 'pushConnection'>(this, {
      client: false,
      connectPush: false,
      pushConnection: false,
    });
  }

  get projects(): ProjectListItemDto[] {
    return this._projects;
  }

  private set projects(projects: ProjectListItemDto[]) {
    this._projects = projects;
  }

  /** The projects an element of the area may get: the active ones of its area. */
  selectableIn(area: LifeAreaDto): ProjectListItemDto[] {
    return this.projects.filter((project) => project.area === area && project.status === 'ACTIVE');
  }

  /** Proposals of the areas that are shown. */
  suggestionsIn(areas: LifeAreaDto[]): ProjectListItemDto[] {
    return this.projects.filter((project) => project.status === 'PROPOSED' && areas.includes(project.area));
  }

  nameOf(id: string | undefined): string | undefined {
    return this.projects.find((project) => project.id === id)?.name;
  }

  start(): void {
    void this.refresh();
    this.pushConnection ??= this.connectPush({
      onSignal: () => void this.refresh(),
      onConnected: () => void this.refresh(),
      onDisconnected: () => undefined,
    });
  }

  async stop(): Promise<void> {
    const connection = this.pushConnection;
    this.pushConnection = null;
    await connection?.close();
  }

  async refresh(): Promise<void> {
    try {
      const { data } = await this.client.GET(LIST_PATH, { params: { query: { page: 0, size: CATALOG_SIZE } } });
      if (data !== undefined) {
        this.projects = data.items.filter((project) => project.status !== 'REJECTED');
      }
    } catch {
      // The selections stay as they are; the next signal or visit loads them again.
    }
  }
}
