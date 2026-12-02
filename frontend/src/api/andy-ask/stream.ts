import type { TokenSource } from '../shared';
import type { AskEvent, AskRequestDto } from './types';

const ASK_PATH = '/ask';
const DATA_PREFIX = 'data:';
const AUTHORIZATION = 'Authorization';
const BEARER = 'Bearer';
const HTTP_BAD_REQUEST = 400;

/** The answer to a question as the events of the server; ends after `done` or `error`. */
export type AskStreamer = (request: AskRequestDto, signal: AbortSignal) => AsyncIterable<AskEvent>;

export class AskStreamError extends Error {
  constructor(readonly status: number) {
    super(`The question was refused with status ${String(status)}`);
  }

  get badRequest(): boolean {
    return this.status === HTTP_BAD_REQUEST;
  }
}

/**
 * Splits a text/event-stream into the data of its events. Lines may be cut anywhere between chunks; an event ends with an
 * empty line, its `data:` lines are joined by newlines.
 */
export async function* parseServerSentEvents(chunks: AsyncIterable<string>): AsyncGenerator<string> {
  let buffer = '';
  let data: string[] = [];
  for await (const chunk of chunks) {
    buffer += chunk;
    const lines = buffer.split(/\r?\n/);
    // split always returns at least one element; the last one is the line that is not complete yet
    buffer = String(lines.pop());
    for (const line of lines) {
      if (line === '') {
        if (data.length > 0) {
          yield data.join('\n');
          data = [];
        }
      } else if (line.startsWith(DATA_PREFIX)) {
        data.push(line.slice(DATA_PREFIX.length).replace(/^ /, ''));
      }
    }
  }
  // A stream that ends without the empty line still delivers its last event.
  if (buffer.startsWith(DATA_PREFIX)) {
    data.push(buffer.slice(DATA_PREFIX.length).replace(/^ /, ''));
  }
  if (data.length > 0) {
    yield data.join('\n');
  }
}

async function* decode(body: ReadableStream<Uint8Array>): AsyncGenerator<string> {
  const reader = body.getReader();
  const decoder = new TextDecoder();
  try {
    for (;;) {
      const { done, value } = await reader.read();
      if (done) {
        return;
      }
      yield decoder.decode(value, { stream: true });
    }
  } finally {
    reader.releaseLock();
  }
}

/**
 * Creates the function that asks a question. `EventSource` cannot POST or send an Authorization header, so the stream is
 * read with `fetch`. Throws {@link AskStreamError} if the server refuses the question.
 */
export function createAskStreamer(baseUrl: string, tokenSource: TokenSource): AskStreamer {
  return async function* ask(request, signal) {
    const headers: Record<string, string> = { 'Content-Type': 'application/json', Accept: 'text/event-stream' };
    const user = await tokenSource.getUser();
    if (user !== null) {
      headers[AUTHORIZATION] = `${BEARER} ${user.access_token}`;
    }
    const response = await fetch(`${baseUrl}${ASK_PATH}`, {
      method: 'POST',
      headers,
      body: JSON.stringify(request),
      signal,
    });
    if (!response.ok || response.body === null) {
      throw new AskStreamError(response.status);
    }
    for await (const data of parseServerSentEvents(decode(response.body))) {
      yield JSON.parse(data) as AskEvent;
    }
  };
}
