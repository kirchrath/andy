import { describe, expect, it } from 'vitest';

import { ASK_CONVERSATION, ASK_MESSAGES, eventStream, fakeAndyAskClient } from '../test';
import { AskStore } from './AskStore';

function createStore() {
  const andyAsk = fakeAndyAskClient();
  return { store: new AskStore(andyAsk.client), andyAsk };
}

function status(code: number) {
  return { data: undefined, error: undefined, response: new Response(null, { status: code }) } as never;
}

describe('AskStore', () => {
  it('that loading should result into the conversations and a failure into a failed state', async () => {
    // given
    const { store, andyAsk } = createStore();

    // when
    await store.loadConversations();

    // then
    expect(store.conversations).toEqual([ASK_CONVERSATION]);
    expect(store.loadState).toBe('loaded');

    // given
    andyAsk.GET.mockResolvedValueOnce(status(500));

    // when
    await store.loadConversations();

    // then
    expect(store.loadState).toBe('failed');

    // given
    andyAsk.GET.mockRejectedValueOnce(new Error('offline'));

    // when
    await store.loadConversations();

    // then
    expect(store.loadState).toBe('failed');
  });

  it('that opening a conversation should result into its messages and a missing one into a new conversation', async () => {
    // given
    const { store, andyAsk } = createStore();

    // when
    await store.open('conversation-1');

    // then
    expect(store.conversationId).toBe('conversation-1');
    expect(store.messages).toEqual(ASK_MESSAGES);

    // given
    andyAsk.GET.mockResolvedValueOnce(status(404));

    // when
    await store.open('gone');

    // then
    expect(store.conversationId).toBeNull();
    expect(store.messages).toEqual([]);

    // given
    andyAsk.GET.mockResolvedValueOnce(status(500));

    // when
    await store.open('broken');

    // then
    expect(store.error).toBe('failed');

    // given
    andyAsk.GET.mockRejectedValueOnce(new Error('offline'));

    // when
    await store.open('offline');

    // then
    expect(store.error).toBe('failed');
  });

  it('that a question in a new conversation should result into a created conversation and the stored messages', async () => {
    // given
    const { store, andyAsk } = createStore();
    const seen: string[] = [];
    andyAsk.POST.mockImplementationOnce(() =>
      Promise.resolve({
        data: { ...ASK_CONVERSATION, id: 'conversation-new' },
        response: new Response(null, { status: 201 }),
      }),
    );
    andyAsk.POST.mockImplementationOnce(() => {
      seen.push(`${store.question ?? ''}|${String(store.asking)}`);
      return Promise.resolve({
        data: eventStream(['token', { text: 'Pack ' }], ['token', { text: 'boxes' }]),
        response: new Response(null, { status: 200 }),
      });
    });

    // when
    await store.ask('  What is open?  ');

    // then
    expect(andyAsk.POST).toHaveBeenNthCalledWith(1, '/conversations');
    expect(andyAsk.POST).toHaveBeenNthCalledWith(2, '/conversations/{id}/messages', {
      params: { path: { id: 'conversation-new' } },
      body: { text: 'What is open?' },
      parseAs: 'stream',
    });
    expect(seen).toEqual(['What is open?|true']);
    expect(store.conversationId).toBe('conversation-new');
    expect(store.messages).toEqual(ASK_MESSAGES);
    expect(store.conversations).toEqual([ASK_CONVERSATION]);
    expect(store.asking).toBe(false);
    expect(store.question).toBeNull();
    expect(store.answer).toBe('');
    expect(store.error).toBeNull();
  });

  it('that the parts of an answer should show while it arrives', async () => {
    // given
    const { store, andyAsk } = createStore();
    await store.open('conversation-1');
    let release: () => void = () => undefined;
    const gate = new Promise<void>((resolve) => {
      release = resolve;
    });
    const shown: string[] = [];
    andyAsk.POST.mockImplementationOnce(() =>
      Promise.resolve({
        data: new ReadableStream<Uint8Array>({
          async start(controller) {
            const encoder = new TextEncoder();
            controller.enqueue(encoder.encode('event:token\ndata:{"text":"Pack "}\n\n'));
            await gate;
            shown.push(store.answer);
            controller.close();
          },
        }),
        response: new Response(null, { status: 200 }),
      }),
    );

    // when
    const asking = store.ask('Again?');
    await new Promise((resolve) => setTimeout(resolve, 10));
    release();
    await asking;

    // then
    expect(shown).toEqual(['Pack ']);
    expect(store.answer).toBe('');
  });

  it('that a failing answer, a missing AI setting and failing requests should result into the matching error', async () => {
    // given
    const { store, andyAsk } = createStore();
    await store.open('conversation-1');
    andyAsk.POST.mockResolvedValueOnce({
      data: eventStream(['token', { text: 'Pack' }], ['error', {}]),
      response: new Response(null, { status: 200 }),
    });

    // when
    await store.ask('One');

    // then
    expect(store.error).toBe('failed');

    // given
    andyAsk.POST.mockResolvedValueOnce(status(409));

    // when
    await store.ask('Two');

    // then
    expect(store.error).toBe('notConfigured');

    // given
    andyAsk.POST.mockResolvedValueOnce(status(500));

    // when
    await store.ask('Three');

    // then
    expect(store.error).toBe('failed');

    // given
    andyAsk.POST.mockResolvedValueOnce({ data: null, response: new Response(null, { status: 200 }) });

    // when
    await store.ask('Three and a half');

    // then
    expect(store.error).toBe('failed');

    // given
    andyAsk.POST.mockRejectedValueOnce(new Error('offline'));

    // when
    await store.ask('Four');

    // then
    expect(store.error).toBe('failed');
  });

  it('that a conversation that cannot be created should result into an error and nothing asked', async () => {
    // given
    const { store, andyAsk } = createStore();
    andyAsk.POST.mockResolvedValueOnce(status(500));

    // when
    await store.ask('Hello');

    // then
    expect(store.error).toBe('failed');
    expect(andyAsk.POST).toHaveBeenCalledTimes(1);
  });

  it('that a blank question and a question while one is asked should result into nothing', async () => {
    // given
    const { store, andyAsk } = createStore();

    // when
    await store.ask('   ');

    // then
    expect(andyAsk.POST).not.toHaveBeenCalled();

    // given
    andyAsk.POST.mockImplementation(() => new Promise(() => undefined));
    void store.ask('First');
    await new Promise((resolve) => setTimeout(resolve, 0));

    // when
    await store.ask('Second');

    // then
    expect(andyAsk.POST).toHaveBeenCalledTimes(1);
  });

  it('that deleting should result into a reloaded list and a new conversation if it was the open one', async () => {
    // given
    const { store, andyAsk } = createStore();
    await store.open('conversation-1');

    // when
    await store.remove('other');

    // then
    expect(andyAsk.DELETE).toHaveBeenCalledWith('/conversations/{id}', { params: { path: { id: 'other' } } });
    expect(store.conversationId).toBe('conversation-1');

    // when
    await store.remove('conversation-1');

    // then
    expect(store.conversationId).toBeNull();

    // given
    andyAsk.DELETE.mockRejectedValueOnce(new Error('offline'));

    // when
    await store.remove('conversation-1');

    // then
    expect(store.error).toBe('failed');
  });

  it('that starting anew should result into an empty conversation', async () => {
    // given
    const { store } = createStore();
    await store.open('conversation-1');

    // when
    store.startNew();

    // then
    expect(store.conversationId).toBeNull();
    expect(store.messages).toEqual([]);
  });
});
