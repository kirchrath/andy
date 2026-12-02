import type {
  AndyAlertClient,
  AndyAppointmentClient,
  AndyCoreClient,
  AndyNoteClient,
  AndyShoppingClient,
  AndyTaskClient,
  AskProposalDto,
  LifeAreaDto,
} from '../api';
import { PATHS, alertPath, appointmentPath, notePath, shoppingItemPath, taskPath } from '../navigation';

const HTTP_CONFLICT = 409;
const MANUAL_PATH = '/inbound-events/manual';
const TASK_PATH = '/tasks/{id}';
const NOTE_PATH = '/notes/{id}';
const APPOINTMENT_PATH = '/appointments/{id}';
const SHOPPING_ITEM_PATH = '/shopping-items/{id}';
const ALERT_TAGS_PATH = '/alerts/{id}/tags';
const ALERT_PROJECT_PATH = '/alerts/{id}/project';

/** What came of executing a proposal: where to see the result, or that it failed (`conflict`: the element changed meanwhile). */
export type ProposalResult = { ok: true; path: string } | { ok: false; conflict: boolean };

export interface ProposalClients {
  core: AndyCoreClient;
  task: AndyTaskClient;
  note: AndyNoteClient;
  appointment: AndyAppointmentClient;
  alert: AndyAlertClient;
  shopping: AndyShoppingClient;
}

function failed(status: number | undefined): ProposalResult {
  return { ok: false, conflict: status === HTTP_CONFLICT };
}

function withProject(projectId: string | undefined): { projectId?: string } {
  return projectId === undefined ? {} : { projectId };
}

/** The tags of an element after removing and adding tags (compared ignoring case; the services normalize them again). */
export function changedTags(current: readonly string[], add: readonly string[], remove: readonly string[]): string[] {
  const removed = new Set(remove.map((tag) => tag.trim().toLowerCase()));
  const kept = current.filter((tag) => !removed.has(tag.toLowerCase()));
  const known = new Set(kept.map((tag) => tag.toLowerCase()));
  const added = add.map((tag) => tag.trim()).filter((tag) => tag !== '' && !known.has(tag.toLowerCase()));
  return [...kept, ...new Set(added)];
}

/**
 * Executes the proposals of Andy that the user confirmed, with the endpoints of the services: a sentence goes to the
 * analysis like the quick input, tasks are completed or reopened, tags and project of an element are changed by loading it
 * and saving it again (alerts have endpoints of their own for this).
 */
export class AskProposalExecutor {
  constructor(private readonly clients: ProposalClients) {}

  async execute(proposal: AskProposalDto, area: LifeAreaDto): Promise<ProposalResult> {
    try {
      return await this.run(proposal, area);
    } catch {
      return failed(undefined);
    }
  }

  private async run(proposal: AskProposalDto, area: LifeAreaDto): Promise<ProposalResult> {
    const { elementId } = proposal;
    switch (proposal.type) {
      case 'CREATE':
        return this.create(proposal, area);
      case 'COMPLETE_TASK':
      case 'REOPEN_TASK':
        return elementId === undefined ? failed(undefined) : this.changeTask(proposal.type, elementId);
      case 'BUY_SHOPPING_ITEM':
      case 'REOPEN_SHOPPING_ITEM':
        return elementId === undefined ? failed(undefined) : this.changeShoppingItem(proposal.type, elementId);
      case 'CHANGE_TAGS':
      case 'SET_PROJECT':
        return elementId === undefined || proposal.elementKind === undefined
          ? failed(undefined)
          : this.change(proposal, elementId);
    }
  }

  private async create(proposal: AskProposalDto, area: LifeAreaDto): Promise<ProposalResult> {
    const { response } = await this.clients.core.POST(MANUAL_PATH, {
      body: { text: proposal.text ?? '', area, ...withProject(proposal.projectId) },
    });
    return response.ok ? { ok: true, path: PATHS.quickInput } : failed(response.status);
  }

  private async changeTask(type: 'COMPLETE_TASK' | 'REOPEN_TASK', id: string): Promise<ProposalResult> {
    const path = type === 'COMPLETE_TASK' ? '/tasks/{id}/complete' : '/tasks/{id}/reopen';
    const { response } = await this.clients.task.POST(path, { params: { path: { id } } });
    return response.ok ? { ok: true, path: taskPath(id) } : failed(response.status);
  }

  private async changeShoppingItem(
    type: 'BUY_SHOPPING_ITEM' | 'REOPEN_SHOPPING_ITEM',
    id: string,
  ): Promise<ProposalResult> {
    const path = type === 'BUY_SHOPPING_ITEM' ? '/shopping-items/{id}/buy' : '/shopping-items/{id}/reopen';
    const { response } = await this.clients.shopping.POST(path, { params: { path: { id } } });
    return response.ok ? { ok: true, path: shoppingItemPath(id) } : failed(response.status);
  }

  private async change(proposal: AskProposalDto, id: string): Promise<ProposalResult> {
    const changeTags = proposal.type === 'CHANGE_TAGS';
    const tags = (current: readonly string[]): string[] =>
      changeTags ? changedTags(current, proposal.addTags ?? [], proposal.removeTags ?? []) : [...current];
    const projectId = (current: string | undefined): string | undefined => (changeTags ? current : proposal.projectId);
    switch (proposal.elementKind) {
      case 'TASK':
        return this.changeTaskData(id, tags, projectId);
      case 'NOTE':
        return this.changeNote(id, tags, projectId);
      case 'APPOINTMENT':
        return this.changeAppointment(id, tags, projectId);
      case 'SHOPPING_ITEM':
        return this.changeShoppingItemProject(id, proposal.projectId);
      case 'ALERT':
        return this.changeAlert(id, changeTags, tags, proposal.projectId);
      default:
        return failed(undefined);
    }
  }

  private async changeTaskData(
    id: string,
    tags: (current: readonly string[]) => string[],
    projectId: (current: string | undefined) => string | undefined,
  ): Promise<ProposalResult> {
    const client = this.clients.task;
    const loaded = await client.GET(TASK_PATH, { params: { path: { id } } });
    if (loaded.data === undefined) {
      return failed(loaded.response.status);
    }
    const { data, audit } = loaded.data;
    const saved = await client.PUT(TASK_PATH, {
      params: { path: { id } },
      body: {
        title: data.title,
        ...(data.description === undefined ? {} : { description: data.description }),
        ...(data.dueDate === undefined ? {} : { dueDate: data.dueDate }),
        priority: data.priority,
        ...withProject(projectId(data.projectId)),
        tags: tags(data.tags),
        version: audit.version,
      },
    });
    return this.saved(saved.response, taskPath(id));
  }

  private async changeNote(
    id: string,
    tags: (current: readonly string[]) => string[],
    projectId: (current: string | undefined) => string | undefined,
  ): Promise<ProposalResult> {
    const client = this.clients.note;
    const loaded = await client.GET(NOTE_PATH, { params: { path: { id } } });
    if (loaded.data === undefined) {
      return failed(loaded.response.status);
    }
    const { data, audit } = loaded.data;
    const saved = await client.PUT(NOTE_PATH, {
      params: { path: { id } },
      body: {
        title: data.title,
        summary: data.summary,
        ...withProject(projectId(data.projectId)),
        tags: tags(data.tags),
        version: audit.version,
      },
    });
    return this.saved(saved.response, notePath(id));
  }

  private async changeAppointment(
    id: string,
    tags: (current: readonly string[]) => string[],
    projectId: (current: string | undefined) => string | undefined,
  ): Promise<ProposalResult> {
    const client = this.clients.appointment;
    const loaded = await client.GET(APPOINTMENT_PATH, { params: { path: { id } } });
    if (loaded.data === undefined) {
      return failed(loaded.response.status);
    }
    const { data, audit } = loaded.data;
    const saved = await client.PUT(APPOINTMENT_PATH, {
      params: { path: { id } },
      body: {
        title: data.title,
        start: data.start,
        ...(data.end === undefined ? {} : { end: data.end }),
        allDay: data.allDay,
        ...(data.location === undefined ? {} : { location: data.location }),
        ...(data.description === undefined ? {} : { description: data.description }),
        ...withProject(projectId(data.projectId)),
        tags: tags(data.tags),
        version: audit.version,
      },
    });
    return this.saved(saved.response, appointmentPath(id));
  }

  /** Items to buy have no tags, so only their project changes. */
  private async changeShoppingItemProject(id: string, projectId: string | undefined): Promise<ProposalResult> {
    const client = this.clients.shopping;
    const loaded = await client.GET(SHOPPING_ITEM_PATH, { params: { path: { id } } });
    if (loaded.data === undefined) {
      return failed(loaded.response.status);
    }
    const { data, audit } = loaded.data;
    const saved = await client.PUT(SHOPPING_ITEM_PATH, {
      params: { path: { id } },
      body: {
        name: data.name,
        ...(data.quantity === undefined ? {} : { quantity: data.quantity }),
        ...(data.unit === undefined ? {} : { unit: data.unit }),
        ...(data.category === undefined ? {} : { category: data.category }),
        ...(data.note === undefined ? {} : { note: data.note }),
        ...withProject(projectId),
        version: audit.version,
      },
    });
    return this.saved(saved.response, shoppingItemPath(id));
  }

  private async changeAlert(
    id: string,
    changeTags: boolean,
    tags: (current: readonly string[]) => string[],
    projectId: string | undefined,
  ): Promise<ProposalResult> {
    const client = this.clients.alert;
    if (!changeTags) {
      const saved = await client.PUT(ALERT_PROJECT_PATH, {
        params: { path: { id } },
        body: withProject(projectId),
      });
      return this.saved(saved.response, alertPath(id));
    }
    const loaded = await client.GET('/alerts/{id}', { params: { path: { id } } });
    if (loaded.data === undefined) {
      return failed(loaded.response.status);
    }
    const saved = await client.PUT(ALERT_TAGS_PATH, {
      params: { path: { id } },
      body: { tags: tags(loaded.data.data.tags) },
    });
    return this.saved(saved.response, alertPath(id));
  }

  private saved(response: Response, path: string): ProposalResult {
    return response.ok ? { ok: true, path } : failed(response.status);
  }
}
