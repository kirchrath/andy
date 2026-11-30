export interface ReadinessOptions {
  fetch?: typeof fetch;
  sleep?: (milliseconds: number) => Promise<void>;
  attempts?: number;
  delayMilliseconds?: number;
}

const DEFAULT_ATTEMPTS = 240;
const DEFAULT_DELAY = 500;

/**
 * Waits until every given address answers with a success (the health endpoints of the services), the first one that does not
 * answer yet is tried again. It gives up after the attempts.
 * @returns whether all addresses answered
 */
export async function waitUntilReady(urls: readonly string[], options: ReadinessOptions = {}): Promise<boolean> {
  const request = options.fetch ?? fetch;
  const sleep =
    options.sleep ?? ((milliseconds: number) => new Promise<void>((resolve) => setTimeout(resolve, milliseconds)));
  const attempts = options.attempts ?? DEFAULT_ATTEMPTS;
  const delay = options.delayMilliseconds ?? DEFAULT_DELAY;
  for (let attempt = 0; attempt < attempts; attempt++) {
    if (await allAnswer(urls, request)) {
      return true;
    }
    await sleep(delay);
  }
  return false;
}

async function allAnswer(urls: readonly string[], request: typeof fetch): Promise<boolean> {
  for (const url of urls) {
    try {
      if (!(await request(url)).ok) {
        return false;
      }
    } catch {
      return false;
    }
  }
  return true;
}
