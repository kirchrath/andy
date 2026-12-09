import { makeAutoObservable } from 'mobx';

import type { AndyTenantClient } from '../api';

export type TagKind = 'tasks' | 'notes' | 'appointments';

type TagFetcher = () => Promise<string[] | undefined>;

/**
 * The tags in use per kind of element, as choices for the tag filter and as suggestions
 * when tags are edited.
 * State lives in private `_` fields; every change goes through a setter, which MobX turns into an action.
 */
export class TagSuggestionStore {
  private _tags: Record<TagKind, string[]> = { tasks: [], notes: [], appointments: [] };

  private readonly fetchers: Record<TagKind, TagFetcher>;

  constructor(client: AndyTenantClient) {
    this.fetchers = {
      tasks: async () => (await client.GET('/tasks/tags')).data,
      notes: async () => (await client.GET('/notes/tags')).data,
      appointments: async () => (await client.GET('/appointments/tags')).data,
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

  /** Loads the tags of the kind; a failure keeps the tags known so far. */
  async load(kind: TagKind): Promise<void> {
    try {
      const tags = await this.fetchers[kind]();
      if (tags !== undefined) {
        this.setTags(kind, tags);
      }
    } catch {
      // Suggestions are optional; the filter and the editor work without them.
    }
  }
}
