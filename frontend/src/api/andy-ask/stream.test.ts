import { afterEach, describe, expect, it, vi } from 'vitest';

import { AskStreamError, createAskStreamer, parseServerSentEvents } from './stream';
import type { AskEvent, AskRequestDto } from './types';

const REQUEST: AskRequestDto = { area: 'WORK', messages: [{ role: 'USER', content: 'What is due?' }] };

async function* chunks(...parts: string[]): AsyncGenerator<string> {
  await Promise.resolve();
  for (const part of parts) {
    yield part;
  }
}

async function collect<T>(iterable: AsyncIterable<T>): Promise<T[]> {
  const items: T[] = [];
  for await (const item of iterable) {
    items.push(item);
  }
  return items;
}

function bodyOf(...parts: string[]): ReadableStream<Uint8Array> {
  const encoder = new TextEncoder();
  return new ReadableStream({
    start(controller) {
      for (const part of parts) {
        controller.enqueue(encoder.encode(part));
      }
      controller.close();
    },
  });
}

describe('parseServerSentEvents', () => {
  it('that events cut anywhere between chunks and with CRLF should result into their data', async () => {
    // when
    const events = await collect(parseServerSentEvents(chunks('data:{"a"', ':1}\n\nda', 'ta: two\r\n\r\n')));

    // then
    expect(events).toEqual(['{"a":1}', 'two']);
  });

  it('that several data lines should be joined and other lines and empty events ignored', async () => {
    // when
    const events = await collect(parseServerSentEvents(chunks(': comment\nevent: x\ndata: a\ndata: b\n\n\n\n')));

    // then
    expect(events).toEqual(['a\nb']);
  });

  it('that a last event without the closing empty line should still be delivered', async () => {
    // when
    const withLine = await collect(parseServerSentEvents(chunks('data: one\n', 'data: two')));
    const withoutData = await collect(parseServerSentEvents(chunks('event: x')));

    // then
    expect(withLine).toEqual(['one\ntwo']);
    expect(withoutData).toEqual([]);
  });
});

describe('createAskStreamer', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('that asking should post the question with the token and yield the events of the stream', async () => {
    // given
    const fetchMock = vi.fn<typeof fetch>(() =>
      Promise.resolve(
        new Response(
          bodyOf('data:{"type":"text","text":"Hi"}\n\n', 'data:{"type":"done","toolCallsLimited":false}\n\n'),
        ),
      ),
    );
    vi.stubGlobal('fetch', fetchMock);
    const ask = createAskStreamer('http://ask', { getUser: () => Promise.resolve({ access_token: 'token' }) });
    const controller = new AbortController();

    // when
    const events: AskEvent[] = await collect(ask(REQUEST, controller.signal));

    // then
    expect(events).toEqual([
      { type: 'text', text: 'Hi' },
      { type: 'done', toolCallsLimited: false },
    ]);
    expect(fetchMock).toHaveBeenCalledWith('http://ask/ask', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Accept: 'text/event-stream', Authorization: 'Bearer token' },
      body: JSON.stringify(REQUEST),
      signal: controller.signal,
    });
  });

  it('that asking without a signed in user should send no token', async () => {
    // given
    const fetchMock = vi.fn<typeof fetch>(() => Promise.resolve(new Response(bodyOf())));
    vi.stubGlobal('fetch', fetchMock);
    const ask = createAskStreamer('http://ask', { getUser: () => Promise.resolve(null) });

    // when
    const events = await collect(ask(REQUEST, new AbortController().signal));

    // then
    expect(events).toEqual([]);
    expect(fetchMock.mock.calls[0]?.[1]).toMatchObject({
      headers: { 'Content-Type': 'application/json', Accept: 'text/event-stream' },
    });
  });

  it('that a refused question should result into an error with the status', async () => {
    // given
    vi.stubGlobal(
      'fetch',
      vi.fn(() => Promise.resolve(new Response('', { status: 400 }))),
    );
    const ask = createAskStreamer('http://ask', { getUser: () => Promise.resolve(null) });

    // when / then
    await expect(collect(ask(REQUEST, new AbortController().signal))).rejects.toMatchObject({
      status: 400,
      badRequest: true,
    });
    vi.stubGlobal(
      'fetch',
      vi.fn(() => Promise.resolve(new Response('', { status: 500 }))),
    );
    await expect(collect(ask(REQUEST, new AbortController().signal))).rejects.toBeInstanceOf(AskStreamError);
    await expect(collect(ask(REQUEST, new AbortController().signal))).rejects.toMatchObject({ badRequest: false });
  });

  it('that a response without a body should result into an error as well', async () => {
    // given
    vi.stubGlobal(
      'fetch',
      vi.fn(() => Promise.resolve(new Response(null, { status: 200 }))),
    );
    const ask = createAskStreamer('http://ask', { getUser: () => Promise.resolve(null) });

    // when / then
    await expect(collect(ask(REQUEST, new AbortController().signal))).rejects.toBeInstanceOf(AskStreamError);
  });
});
