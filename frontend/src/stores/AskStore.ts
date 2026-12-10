import { makeAutoObservable } from 'mobx';

import type { AndyTenantClient, AskConversationDto, AskMessageDto, AskTokenDto } from '../api';
import { readServerEvents } from '../services';

const HTTP_NOT_FOUND = 404;
const HTTP_CONFLICT = 409;

export type AskLoadState = 'idle' | 'loading' | 'loaded' | 'failed';
/** `notConfigured`: the tenant has no AI setting; `failed`: the question or the answer did not work. */
export type AskError = 'notConfigured' | 'failed';

/**
 * The conversations of the member and the one that is open: questions, answers and the answer that is arriving.
 * The list and the open conversation are reloaded when an answer is complete, so the titles and the sources are the stored ones.
 */
export class AskStore {
  private _conversations: AskConversationDto[] = [];
  private _loadState: AskLoadState = 'idle';
  private _conversationId: string | null = null;
  private _messages: AskMessageDto[] = [];
  private _question: string | null = null;
  private _answer = '';
  private _asking = false;
  private _error: AskError | null = null;

  private readonly client: AndyTenantClient;

  constructor(client: AndyTenantClient) {
    this.client = client;
    makeAutoObservable<AskStore, 'client'>(this, { client: false });
  }

  get conversations(): AskConversationDto[] {
    return this._conversations;
  }

  private set conversations(conversations: AskConversationDto[]) {
    this._conversations = conversations;
  }

  get loadState(): AskLoadState {
    return this._loadState;
  }

  private set loadState(loadState: AskLoadState) {
    this._loadState = loadState;
  }

  /** The open conversation; `null` for a new one, which is created with its first question. */
  get conversationId(): string | null {
    return this._conversationId;
  }

  private set conversationId(conversationId: string | null) {
    this._conversationId = conversationId;
  }

  get messages(): AskMessageDto[] {
    return this._messages;
  }

  private set messages(messages: AskMessageDto[]) {
    this._messages = messages;
  }

  /** The question that is being answered; it is not part of `messages` until the answer is complete. */
  get question(): string | null {
    return this._question;
  }

  private set question(question: string | null) {
    this._question = question;
  }

  /** The part of the answer that has arrived. */
  get answer(): string {
    return this._answer;
  }

  private set answer(answer: string) {
    this._answer = answer;
  }

  get asking(): boolean {
    return this._asking;
  }

  private set asking(asking: boolean) {
    this._asking = asking;
  }

  get error(): AskError | null {
    return this._error;
  }

  private set error(error: AskError | null) {
    this._error = error;
  }

  async loadConversations(): Promise<void> {
    this.loadState = 'loading';
    try {
      const { data } = await this.client.GET('/conversations');
      if (data === undefined) {
        this.loadState = 'failed';
        return;
      }
      this.conversations = data;
      this.loadState = 'loaded';
    } catch {
      this.loadState = 'failed';
    }
  }

  /** Opens a conversation; one that is gone (or not the member's) leaves a new conversation. */
  async open(id: string): Promise<void> {
    this.reset(id);
    await this.loadMessages(id);
  }

  /** A new conversation: it is created when the first question is asked. */
  startNew(): void {
    this.reset(null);
  }

  async remove(id: string): Promise<void> {
    try {
      await this.client.DELETE('/conversations/{id}', { params: { path: { id } } });
    } catch {
      this.error = 'failed';
      return;
    }
    if (this.conversationId === id) {
      this.reset(null);
    }
    await this.loadConversations();
  }

  async ask(text: string): Promise<void> {
    const trimmed = text.trim();
    if (trimmed === '' || this.asking) {
      return;
    }
    this.asking = true;
    this.error = null;
    this.answer = '';
    this.question = trimmed;
    try {
      await this.stream(this.conversationId ?? (await this.create()), trimmed);
    } catch {
      this.error = 'failed';
    } finally {
      this.asking = false;
      this.question = null;
      this.answer = '';
    }
    await this.refresh();
  }

  private async create(): Promise<string> {
    const { data } = await this.client.POST('/conversations');
    if (data === undefined) {
      throw new Error('The conversation could not be created');
    }
    this.conversationId = data.id;
    return data.id;
  }

  private async stream(id: string, text: string): Promise<void> {
    const { data, response } = await this.client.POST('/conversations/{id}/messages', {
      params: { path: { id } },
      body: { text },
      parseAs: 'stream',
    });
    if (data === undefined || data === null) {
      this.error = response.status === HTTP_CONFLICT ? 'notConfigured' : 'failed';
      return;
    }
    for await (const { event, data: payload } of readServerEvents(data)) {
      if (event === 'token') {
        this.answer += (JSON.parse(payload) as AskTokenDto).text;
      } else if (event === 'error') {
        this.error = 'failed';
      }
    }
  }

  /** The stored state after a question: the list for its titles, the conversation for the answer and its sources. */
  private async refresh(): Promise<void> {
    await this.loadConversations();
    if (this.conversationId !== null) {
      await this.loadMessages(this.conversationId);
    }
  }

  private async loadMessages(id: string): Promise<void> {
    try {
      const { data, response } = await this.client.GET('/conversations/{id}', { params: { path: { id } } });
      if (data !== undefined) {
        this.messages = data.messages;
      } else if (response.status === HTTP_NOT_FOUND) {
        this.reset(null);
      } else {
        this.error = 'failed';
      }
    } catch {
      this.error = 'failed';
    }
  }

  private reset(id: string | null): void {
    this.conversationId = id;
    this.messages = [];
    this.question = null;
    this.answer = '';
    this.error = null;
  }
}
