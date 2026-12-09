import { makeAutoObservable } from 'mobx';

import type { AndyTenantClient } from '../api';

const GROUP_SIZE = 10;

export type ProjectElementKind = 'tasks' | 'appointments' | 'notes';
export interface ProjectElement {
  id: string;
  title: string;
}
export interface ProjectElementGroup {
  items: ProjectElement[];
  totalCount: number;
}
const EMPTY_GROUP: ProjectElementGroup = { items: [], totalCount: 0 };

/** The elements of a project, grouped by kind, for the detail page of the project. */
export class ProjectElementsStore {
  private _groups: Record<ProjectElementKind, ProjectElementGroup> = {
    tasks: EMPTY_GROUP,
    appointments: EMPTY_GROUP,
    notes: EMPTY_GROUP,
  };
  private _loadError = false;

  private readonly client: AndyTenantClient;
  /** Only the response of the latest project is shown. */
  private latestProject: string | null = null;

  constructor(client: AndyTenantClient) {
    this.client = client;
    makeAutoObservable<ProjectElementsStore, 'client' | 'latestProject'>(this, {
      client: false,
      latestProject: false,
    });
  }

  get groups(): Record<ProjectElementKind, ProjectElementGroup> {
    return this._groups;
  }

  private set groups(groups: Record<ProjectElementKind, ProjectElementGroup>) {
    this._groups = groups;
  }

  get loadError(): boolean {
    return this._loadError;
  }

  private set loadError(loadError: boolean) {
    this._loadError = loadError;
  }

  async load(projectId: string): Promise<void> {
    this.latestProject = projectId;
    this.loadError = false;
    const query = { page: 0, size: GROUP_SIZE, project: projectId };
    try {
      const [tasks, appointments, notes] = await Promise.all([
        this.client.GET('/tasks', { params: { query } }),
        this.client.GET('/appointments', { params: { query: { ...query, period: 'ALL' } } }),
        this.client.GET('/notes', { params: { query } }),
      ]);
      if (projectId !== this.latestProject) {
        return;
      }
      if (!tasks.data || !appointments.data || !notes.data) {
        this.loadError = true;
        return;
      }
      this.groups = {
        tasks: group(tasks.data),
        appointments: group(appointments.data),
        notes: group(notes.data),
      };
    } catch {
      if (projectId === this.latestProject) {
        this.loadError = true;
      }
    }
  }
}

function group(list: { items: ProjectElement[]; totalCount: number }): ProjectElementGroup {
  return { items: list.items.map(({ id, title }) => ({ id, title })), totalCount: list.totalCount };
}
