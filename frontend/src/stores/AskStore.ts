import { makeAutoObservable, reaction } from 'mobx';

import type {
  AndyAskClient,
  AskEvent,
  AskMessageDto,
  AskProposalDto,
  AskSourceDto,
  AskStepEventDto,
  AskStreamer,
  LifeAreaDto,
} from '../api';
import { ALL_LIFE_AREAS, type LifeAreaStore } from './LifeAreaStore';
import type { AskProposalExecutor } from './AskProposalExecutor';

const STATUS_PATH = '/ask/status';

export type AskStatus = 'unknown' | 'ready' | 'notConfigured' | 'failed';
export type MessageState = 'streaming' | 'done' | 'error' | 'cancelled';
export type ProposalState = 'open' | 'applying' | 'done' | 'conflict' | 'failed' | 'discarded';

/** A proposal of Andy as a card: the user may change it, then confirm or discard it. */
export interface ProposalCard {
  readonly id: number;
  proposal: AskProposalDto;
  state: ProposalState;
  /** Where to see the result once the proposal is done. */
  path: string | null;
}

export interface ChatMessage {
  readonly id: number;
  readonly role: 'USER' | 'ASSISTANT';
  text: string;
  steps: AskStepEventDto[];
  sources: AskSourceDto[];
  proposals: ProposalCard[];
  state: MessageState;
  /** What went wrong, e.g. `NOT_CONFIGURED`, `NO_TOOL_SUPPORT`, `NO_ANSWER` or `FAILED`. */
  errorCode: string | null;
  /** Andy had to answer with what it had found, for want of tool calls. */
  limited: boolean;
}

/**
 * The questions to Andy: the conversation of the shown life area (kept only until the area changes or the user starts a new
 * one), the answer that streams in, and the proposals of Andy that the user confirms. Nothing is stored by the backend.
 * State lives in private `_` fields; every change goes through a setter or an action of this store.
 */
export class AskStore {
  private _messages: ChatMessage[] = [];
  private _status: AskStatus = 'unknown';
  private _chosenArea: LifeAreaDto | null = null;
  private _busy = false;
  private _open = false;

  private readonly client: AndyAskClient;
  private readonly streamer: AskStreamer;
  private readonly executor: AskProposalExecutor;
  private readonly lifeAreaStore: LifeAreaStore;
  private nextId = 1;
  private controller: AbortController | null = null;

  constructor(
    client: AndyAskClient,
    streamer: AskStreamer,
    executor: AskProposalExecutor,
    lifeAreaStore: LifeAreaStore,
  ) {
    this.client = client;
    this.streamer = streamer;
    this.executor = executor;
    this.lifeAreaStore = lifeAreaStore;
    makeAutoObservable<AskStore, 'client' | 'streamer' | 'executor' | 'lifeAreaStore' | 'nextId' | 'controller'>(this, {
      client: false,
      streamer: false,
      executor: false,
      lifeAreaStore: false,
      nextId: false,
      controller: false,
    });
    // A conversation belongs to one life area: another area starts a new one.
    reaction(
      () => this.area,
      () => {
        this.reset();
        if (this._open) {
          void this.loadStatus();
        }
      },
    );
  }

  get messages(): ChatMessage[] {
    return this._messages;
  }

  private set messages(messages: ChatMessage[]) {
    this._messages = messages;
  }

  get status(): AskStatus {
    return this._status;
  }

  private set status(status: AskStatus) {
    this._status = status;
  }

  get busy(): boolean {
    return this._busy;
  }

  private set busy(busy: boolean) {
    this._busy = busy;
  }

  private get chosenArea(): LifeAreaDto | null {
    return this._chosenArea;
  }

  private set chosenArea(area: LifeAreaDto | null) {
    this._chosenArea = area;
  }

  /** The area of the questions: the shown one; with all areas shown the user has to choose one. */
  get area(): LifeAreaDto | null {
    const { filter } = this.lifeAreaStore;
    return filter === ALL_LIFE_AREAS ? this.chosenArea : filter;
  }

  /** Whether the user has to choose an area first (all areas are shown). */
  get needsArea(): boolean {
    return this.area === null;
  }

  get canAsk(): boolean {
    return this.area !== null && !this.busy && this.status !== 'notConfigured';
  }

  chooseArea(area: LifeAreaDto): void {
    this.chosenArea = area;
  }

  /** The page is shown: checks whether the area has an AI provider. */
  async open(): Promise<void> {
    this._open = true;
    await this.loadStatus();
  }

  close(): void {
    this._open = false;
  }

  /** Starts a new conversation. */
  reset(): void {
    this.cancel();
    this.messages = [];
  }

  /** Stops the answer that is streaming in. */
  cancel(): void {
    this.controller?.abort();
  }

  async loadStatus(): Promise<void> {
    const { area } = this;
    if (area === null) {
      this.status = 'unknown';
      return;
    }
    this.status = 'unknown';
    try {
      const { data } = await this.client.GET(STATUS_PATH, { params: { query: { area } } });
      // The area may have changed while waiting.
      if (this.area === area) {
        this.status = data === undefined ? 'failed' : data.configured ? 'ready' : 'notConfigured';
      }
    } catch {
      this.status = 'failed';
    }
  }

  /** Asks Andy; the answer streams into a new message. */
  async ask(text: string): Promise<void> {
    const { area } = this;
    const question = text.trim();
    if (area === null || question === '' || !this.canAsk) {
      return;
    }
    const history = this.history();
    this.addMessage('USER', question, 'done');
    const answer = this.addMessage('ASSISTANT', '', 'streaming');
    const controller = new AbortController();
    this.controller = controller;
    this.busy = true;
    try {
      const request = { area, messages: [...history, { role: 'USER' as const, content: question }] };
      for await (const event of this.streamer(request, controller.signal)) {
        this.apply(answer.id, event);
      }
      this.finishStreaming(answer.id, 'error', 'FAILED');
    } catch {
      this.finishStreaming(answer.id, controller.signal.aborted ? 'cancelled' : 'error', 'FAILED');
    } finally {
      this.controller = null;
      this.busy = false;
    }
  }

  updateProposal(cardId: number, changes: Partial<AskProposalDto>): void {
    const card = this.card(cardId);
    if (card?.state === 'open') {
      card.proposal = { ...card.proposal, ...changes };
    }
  }

  /** Changes the project of a proposal; no project removes it from the element. */
  changeProposalProject(cardId: number, projectId: string | undefined): void {
    const card = this.card(cardId);
    if (card?.state === 'open') {
      const proposal = { ...card.proposal };
      delete proposal.projectName;
      if (projectId === undefined) {
        delete proposal.projectId;
      } else {
        proposal.projectId = projectId;
      }
      card.proposal = proposal;
    }
  }

  discardProposal(cardId: number): void {
    const card = this.card(cardId);
    if (card?.state === 'open') {
      card.state = 'discarded';
    }
  }

  /** Executes the proposal on the card with the endpoints of the services. */
  async applyProposal(cardId: number): Promise<void> {
    const { area } = this;
    const card = this.card(cardId);
    if (area === null || card?.state !== 'open') {
      return;
    }
    this.setCard(card, 'applying', null);
    const result = await this.executor.execute(card.proposal, area);
    if (result.ok) {
      this.setCard(card, 'done', result.path);
    } else {
      this.setCard(card, result.conflict ? 'conflict' : 'failed', null);
    }
  }

  private setCard(card: ProposalCard, state: ProposalState, path: string | null): void {
    card.state = state;
    card.path = path;
  }

  private card(cardId: number): ProposalCard | undefined {
    return this.messages.flatMap((message) => message.proposals).find((card) => card.id === cardId);
  }

  /** The finished messages of the conversation; what failed or was cut off is not sent again. */
  private history(): AskMessageDto[] {
    return this.messages
      .filter((message) => message.state === 'done' && message.text !== '')
      .map((message) => ({ role: message.role, content: message.text }));
  }

  private addMessage(role: ChatMessage['role'], text: string, state: MessageState): ChatMessage {
    this.messages.push({
      id: this.nextId++,
      role,
      text,
      steps: [],
      sources: [],
      proposals: [],
      state,
      errorCode: null,
      limited: false,
    });
    return this.messages[this.messages.length - 1] as ChatMessage;
  }

  private message(id: number): ChatMessage | undefined {
    return this.messages.find((message) => message.id === id);
  }

  private apply(id: number, event: AskEvent): void {
    const message = this.message(id);
    if (message === undefined) {
      return;
    }
    switch (event.type) {
      case 'text':
        message.text += event.text;
        break;
      case 'step':
        message.steps.push(event);
        break;
      case 'sources':
        message.sources = event.sources;
        break;
      case 'proposal':
        message.proposals.push({ id: this.nextId++, proposal: event.proposal, state: 'open', path: null });
        break;
      case 'done':
        message.state = 'done';
        message.limited = event.toolCallsLimited;
        break;
      case 'error':
        message.state = 'error';
        message.errorCode = event.code;
        break;
    }
  }

  /** A stream that ends without `done` or `error` (or fails) leaves the message unfinished. */
  private finishStreaming(id: number, state: MessageState, errorCode: string): void {
    const message = this.message(id);
    if (message?.state === 'streaming') {
      message.state = state;
      message.errorCode = state === 'error' ? errorCode : null;
    }
  }
}
