import { describe, expect, it, vi } from 'vitest';

import { waitUntilReady } from '../src/readiness.ts';
import { healthUrls, SERVICES } from '../src/services.ts';

const ok = () => Promise.resolve(new Response(null, { status: 200 }));
const down = () => Promise.resolve(new Response(null, { status: 503 }));

describe('waitUntilReady', () => {
  it('that answering addresses should result into ready at once', async () => {
    // given
    const sleep = vi.fn(() => Promise.resolve());

    // when / then
    expect(await waitUntilReady(['a', 'b'], { fetch: vi.fn(ok), sleep })).toBe(true);
    expect(sleep).not.toHaveBeenCalled();
  });

  it('that an address that answers late or fails should be tried again', async () => {
    // given
    const request = vi
      .fn<() => Promise<Response>>()
      .mockRejectedValueOnce(new Error('refused'))
      .mockImplementationOnce(down)
      .mockImplementation(ok);
    const sleep = vi.fn(() => Promise.resolve());

    // when
    const ready = await waitUntilReady(['a'], { fetch: request, sleep, delayMilliseconds: 7 });

    // then
    expect(ready).toBe(true);
    expect(sleep).toHaveBeenCalledTimes(2);
    expect(sleep).toHaveBeenCalledWith(7);
  });

  it('that giving up should result into not ready', async () => {
    // when / then
    expect(await waitUntilReady(['a'], { fetch: vi.fn(down), sleep: () => Promise.resolve(), attempts: 3 })).toBe(
      false,
    );
  });

  it('that the default sleep and fetch should work', async () => {
    // given
    vi.stubGlobal('fetch', vi.fn(ok));

    // when / then
    expect(await waitUntilReady(['a'])).toBe(true);
    vi.unstubAllGlobals();
    vi.stubGlobal('fetch', vi.fn(down));
    expect(await waitUntilReady(['a'], { attempts: 1, delayMilliseconds: 1 })).toBe(false);
    vi.unstubAllGlobals();
  });

  it('that every service should have a health address', () => {
    // when / then
    expect(healthUrls('http://x')).toEqual(SERVICES.map((service) => `http://x/api/andy-${service}/actuator/health`));
  });
});
