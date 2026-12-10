import { describe, expect, it } from 'vitest';

import { readServerEvents, type ServerEvent } from './serverEvents';

function streamOf(...chunks: string[]): ReadableStream<Uint8Array> {
  const encoder = new TextEncoder();
  return new ReadableStream({
    start(controller) {
      for (const chunk of chunks) {
        controller.enqueue(encoder.encode(chunk));
      }
      controller.close();
    },
  });
}

async function collect(stream: ReadableStream<Uint8Array>): Promise<ServerEvent[]> {
  const events: ServerEvent[] = [];
  for await (const event of readServerEvents(stream)) {
    events.push(event);
  }
  return events;
}

describe('readServerEvents', () => {
  it('that events split over several chunks should result into whole events', async () => {
    // given
    const stream = streamOf('event:token\ndata: {"te', 'xt":"a"}\n\nevent:done\r\ndata:x\r\n', '\r\n');

    // when
    const events = await collect(stream);

    // then
    expect(events).toEqual([
      { event: 'token', data: '{"text":"a"}' },
      { event: 'done', data: 'x' },
    ]);
  });

  it('that multi-line data, comments and a missing name should result into one message', async () => {
    // given
    const stream = streamOf(': ping\n\n', 'data: a\ndata: b\n\n', 'ignored line\nretry: 5\nevent: lonely\n\n');

    // when
    const events = await collect(stream);

    // then
    expect(events).toEqual([{ event: 'message', data: 'a\nb' }]);
  });

  it('that an unfinished event at the end of the stream should be dropped', async () => {
    // given
    const stream = streamOf('event:token\ndata:1\n\nevent:token\ndata:2');

    // when
    const events = await collect(stream);

    // then
    expect(events).toEqual([{ event: 'token', data: '1' }]);
  });
});
