import { makeAutoObservable } from 'mobx';

import type {
  AndyAlertClient,
  AndyAppointmentClient,
  AndyContractClient,
  AndyInvoiceClient,
  AndyNoteClient,
  AndyTaskClient,
  LifeAreaDto,
} from '../api';

export type TagKind = 'tasks' | 'notes' | 'appointments' | 'alerts' | 'invoices' | 'contracts';

export interface TagSuggestionClients {
  taskClient: AndyTaskClient;
  noteClient: AndyNoteClient;
  appointmentClient: AndyAppointmentClient;
  alertClient: AndyAlertClient;
  invoiceClient: AndyInvoiceClient;
  contractClient: AndyContractClient;
}

export interface TagQuery {
  area?: LifeAreaDto[];
}

type TagFetcher = (query: TagQuery) => Promise<string[] | undefined>;

/**
 * The tags in use per kind of element (of the shown life areas), as choices for the tag filter and as suggestions
 * when tags are edited.
 * State lives in private `_` fields; every change goes through a setter, which MobX turns into an action.
 */
export class TagSuggestionStore {
  private _tags: Record<TagKind, string[]> = {
    tasks: [],
    notes: [],
    appointments: [],
    alerts: [],
    invoices: [],
    contracts: [],
  };

  private readonly fetchers: Record<TagKind, TagFetcher>;

  constructor({
    taskClient,
    noteClient,
    appointmentClient,
    alertClient,
    invoiceClient,
    contractClient,
  }: TagSuggestionClients) {
    this.fetchers = {
      tasks: async (query) => (await taskClient.GET('/tasks/tags', { params: { query } })).data,
      notes: async (query) => (await noteClient.GET('/notes/tags', { params: { query } })).data,
      appointments: async (query) => (await appointmentClient.GET('/appointments/tags', { params: { query } })).data,
      alerts: async (query) => (await alertClient.GET('/alerts/tags', { params: { query } })).data,
      invoices: async (query) => (await invoiceClient.GET('/invoices/tags', { params: { query } })).data,
      contracts: async (query) => (await contractClient.GET('/contracts/tags', { params: { query } })).data,
    };
    makeAutoObservable<TagSuggestionStore, 'fetchers'>(this, { fetchers: false });
  }

  /** The tags of all kinds together, sorted, without duplicates. */
  get allTags(): string[] {
    return [...new Set(Object.values(this._tags).flat())].sort();
  }

  tagsOf(kind: TagKind): string[] {
    return this._tags[kind];
  }

  private setTags(kind: TagKind, tags: string[]): void {
    this._tags = { ...this._tags, [kind]: tags };
  }

  /** Loads the tags of the areas of the query (all areas when it has none); a failure keeps the tags known so far. */
  async load(kind: TagKind, query: TagQuery = {}): Promise<void> {
    try {
      const tags = await this.fetchers[kind](query);
      if (tags !== undefined) {
        this.setTags(kind, tags);
      }
    } catch {
      // Suggestions are optional; the filter and the editor work without them.
    }
  }
}
