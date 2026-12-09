import { afterEach, describe, expect, it, vi } from 'vitest';

import { browserWebPush } from './webPush';

function pushSubscription(keys: { p256dh: string; auth: string } | undefined, jsonEndpoint = 'https://push.example/1') {
  return {
    endpoint: 'https://push.example/1',
    toJSON: () => ({ endpoint: jsonEndpoint, keys }),
    unsubscribe: vi.fn(() => Promise.resolve(true)),
  };
}

function stubBrowser(existing: ReturnType<typeof pushSubscription> | null) {
  const created = pushSubscription({ p256dh: 'p', auth: 'a' });
  const subscribe = vi.fn(() => Promise.resolve(created));
  const getSubscription = vi.fn(() => Promise.resolve(existing));
  const register = vi.fn(() => Promise.resolve());
  vi.stubGlobal('PushManager', function PushManager() {});
  Object.defineProperty(navigator, 'serviceWorker', {
    configurable: true,
    value: { register, ready: Promise.resolve({ pushManager: { getSubscription, subscribe } }) },
  });
  return { subscribe, register };
}

describe('browserWebPush', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    Reflect.deleteProperty(navigator, 'serviceWorker');
  });

  it('that a browser without service workers or push should result into unsupported', () => {
    // when / then
    expect(browserWebPush.supported()).toBe(false);

    // given
    vi.stubGlobal('PushManager', function PushManager() {});

    // when / then
    expect(browserWebPush.supported()).toBe(false);

    // given
    stubBrowser(null);

    // when / then
    expect(browserWebPush.supported()).toBe(true);
  });

  it('that no subscription should result into null and an existing one into its data', async () => {
    // given
    stubBrowser(null);

    // when / then
    expect(await browserWebPush.current()).toBeNull();
    expect(await browserWebPush.unsubscribe()).toBeNull();

    // given
    stubBrowser(pushSubscription({ p256dh: 'p', auth: 'a' }));

    // when / then
    expect(await browserWebPush.current()).toEqual({ endpoint: 'https://push.example/1', p256dh: 'p', auth: 'a' });
  });

  it('that a subscription without data should result into the endpoint of the subscription and empty keys', async () => {
    // given
    const existing = { ...pushSubscription(undefined), toJSON: () => ({}) as { endpoint: string; keys: undefined } };
    stubBrowser(existing);

    // when / then
    expect(await browserWebPush.current()).toEqual({ endpoint: 'https://push.example/1', p256dh: '', auth: '' });
  });

  it('that subscribing should register the worker and hand over the key as bytes', async () => {
    // given
    const { subscribe, register } = stubBrowser(null);

    // when
    const subscription = await browserWebPush.subscribe('_-8');

    // then
    expect(register).toHaveBeenCalledWith('/sw.js');
    expect(subscription).toEqual({ endpoint: 'https://push.example/1', p256dh: 'p', auth: 'a' });
    expect(subscribe).toHaveBeenCalledWith({
      userVisibleOnly: true,
      applicationServerKey: new Uint8Array([0xff, 0xef]),
    });
  });

  it('that unsubscribing should cancel the subscription and result into its endpoint', async () => {
    // given
    const existing = pushSubscription({ p256dh: 'p', auth: 'a' });
    stubBrowser(existing);

    // when
    const endpoint = await browserWebPush.unsubscribe();

    // then
    expect(existing.unsubscribe).toHaveBeenCalledOnce();
    expect(endpoint).toBe('https://push.example/1');
  });
});
