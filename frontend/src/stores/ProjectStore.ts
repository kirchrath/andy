import { makeAutoObservable } from 'mobx';

import type { AndyProjectClient, ProjectCreateDto, ProjectDto, ProjectUpdateDto } from '../api';
import type { LoadState } from './TaskStore';

const PROJECT_PATH = '/projects/{id}';
const ARCHIVE_PATH = '/projects/{id}/archive';
const CREATE_PATH = '/projects';
const CONFIRM_PATH = '/projects/{id}/confirm';
const REJECT_PATH = '/projects/{id}/reject';
const REACTIVATE_PATH = '/projects/{id}/reactivate';
const HTTP_BAD_REQUEST = 400;
const HTTP_NOT_FOUND = 404;
const HTTP_CONFLICT = 409;

export type ProjectSaveError = 'conflict' | 'invalid' | 'failed';
export type ProjectChanges = Omit<ProjectUpdateDto, 'version'>;

/**
 * One project on its detail page (or its form): loading, creating, editing and changing its status.
 * State lives in private `_` fields; every change goes through a setter, which MobX turns into an action.
 */
export class ProjectStore {
  private _id: string | null = null;
  private _project: ProjectDto | null = null;
  private _loadState: LoadState = 'idle';
  private _saving = false;
  private _saveError: ProjectSaveError | null = null;
  private _statusChanging = false;
  private _statusError = false;

  private readonly client: AndyProjectClient;

  constructor(client: AndyProjectClient) {
    this.client = client;
    makeAutoObservable<ProjectStore, 'client'>(this, { client: false });
  }

  get id(): string | null {
    return this._id;
  }

  private set id(id: string | null) {
    this._id = id;
  }

  get project(): ProjectDto | null {
    return this._project;
  }

  private set project(project: ProjectDto | null) {
    this._project = project;
  }

  get loadState(): LoadState {
    return this._loadState;
  }

  private set loadState(loadState: LoadState) {
    this._loadState = loadState;
  }

  get saving(): boolean {
    return this._saving;
  }

  private set saving(saving: boolean) {
    this._saving = saving;
  }

  get saveError(): ProjectSaveError | null {
    return this._saveError;
  }

  private set saveError(saveError: ProjectSaveError | null) {
    this._saveError = saveError;
  }

  get statusChanging(): boolean {
    return this._statusChanging;
  }

  private set statusChanging(statusChanging: boolean) {
    this._statusChanging = statusChanging;
  }

  get statusError(): boolean {
    return this._statusError;
  }

  private set statusError(statusError: boolean) {
    this._statusError = statusError;
  }

  async load(id: string): Promise<void> {
    if (id !== this.id) {
      this.project = null;
    }
    this.id = id;
    this.loadState = 'loading';
    this.saveError = null;
    this.statusError = false;
    try {
      const { data, response } = await this.client.GET(PROJECT_PATH, { params: { path: { id } } });
      if (id !== this.id) {
        return;
      }
      if (data === undefined) {
        this.project = null;
        this.loadState = response.status === HTTP_NOT_FOUND ? 'notFound' : 'failed';
        return;
      }
      this.project = data;
      this.loadState = 'loaded';
    } catch {
      if (id === this.id) {
        this.loadState = 'failed';
      }
    }
  }

  /** Forgets the error of a previous form, e.g. when another form is opened. */
  clearSaveError(): void {
    this.saveError = null;
  }

  /** Loads the current state again, e.g. after a conflict. */
  async reload(): Promise<void> {
    if (this.id !== null) {
      await this.load(this.id);
    }
  }

  /** Saves the changes against the loaded version; returns whether they were saved. */
  async save(changes: ProjectChanges): Promise<boolean> {
    const { id, project: loaded } = this;
    if (id === null || loaded === null) {
      return false;
    }
    this.saving = true;
    this.saveError = null;
    try {
      const { data, response } = await this.client.PUT(PROJECT_PATH, {
        params: { path: { id } },
        body: { ...changes, version: loaded.audit.version },
      });
      if (data === undefined) {
        this.saveError = this.saveErrorOf(response.status);
        return false;
      }
      this.project = data;
      return true;
    } catch {
      this.saveError = 'failed';
      return false;
    } finally {
      this.saving = false;
    }
  }

  /** Creates a project, active at once; returns its id or null, the reason is in {@link saveError}. */
  async create(project: ProjectCreateDto): Promise<string | null> {
    this.saving = true;
    this.saveError = null;
    try {
      const { data, response } = await this.client.POST(CREATE_PATH, { body: project });
      if (data === undefined) {
        this.saveError = this.saveErrorOf(response.status);
        return null;
      }
      return data.id;
    } catch {
      this.saveError = 'failed';
      return null;
    } finally {
      this.saving = false;
    }
  }

  async archive(): Promise<void> {
    await this.changeStatus(ARCHIVE_PATH);
  }

  async confirm(): Promise<void> {
    await this.changeStatus(CONFIRM_PATH);
  }

  async reject(): Promise<void> {
    await this.changeStatus(REJECT_PATH);
  }

  async reactivate(): Promise<void> {
    await this.changeStatus(REACTIVATE_PATH);
  }

  private async changeStatus(
    path: typeof ARCHIVE_PATH | typeof REACTIVATE_PATH | typeof CONFIRM_PATH | typeof REJECT_PATH,
  ): Promise<void> {
    const { id } = this;
    if (id === null) {
      return;
    }
    this.statusChanging = true;
    this.statusError = false;
    try {
      const { data } = await this.client.POST(path, { params: { path: { id } } });
      if (data === undefined) {
        this.statusError = true;
        return;
      }
      this.project = data;
    } catch {
      this.statusError = true;
    } finally {
      this.statusChanging = false;
    }
  }

  private saveErrorOf(status: number): ProjectSaveError {
    if (status === HTTP_CONFLICT) {
      return 'conflict';
    }
    return status === HTTP_BAD_REQUEST ? 'invalid' : 'failed';
  }
}
