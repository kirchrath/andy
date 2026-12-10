import { describe, expect, it } from 'vitest';

import type { NotifierPermission } from '../services';
import { fakeAndyWebPushClient, fakeNotifier, fakeWebPushBrowser, PUSH_SUBSCRIPTION } from '../test';
import { WebPushStore } from './WebPushStore';

interface Options {
  key?: string | null;
  supported?: boolean;
  subscribed?: boolean;
  permission?: NotifierPermission;
}

function createStore({
  key = 'public-key',
  supported = true,
  subscribed = false,
  permission = 'granted',
}: Options = {}) {
  const andy = fakeAndyWebPushClient(key);
  const web = fakeWebPushBrowser(subscribed, supported);
  const notifier = fakeNotifier('default', permission);
  return { store: new WebPushStore(andy.client, web.browser, notifier.notifier), andy, web };
}

describe('WebPushStore', () => {
  it('that a browser without Web Push should result into nothing offered and no request', async () => {
    // given
    const { store, andy } = createStore({ supported: false });

    // when
    await store.load();

    // then
    expect(store.available).toBe(false);
    expect(andy.GET).not.toHaveBeenCalled();
  });

  it('that a key should result into an offer that knows whether the browser is subscribed', async () => {
    // given
    const none = createStore();
    const done = createStore({ subscribed: true });

    // when
    await none.store.load();
    await done.store.load();

    // then
    expect(none.store.available).toBe(true);
    expect(none.store.subscribed).toBe(false);
    expect(done.store.subscribed).toBe(true);
  });

  it('that a service without a key or a failing request should result into nothing offered', async () => {
    // given
    const { store, andy } = createStore({ key: null, subscribed: true });

    // when
    await store.load();

    // then
    expect(store.available).toBe(false);
    expect(store.subscribed).toBe(false);

    // given
    andy.GET.mockRejectedValueOnce(new Error('offline'));

    // when
    await store.load();

    // then
    expect(store.available).toBe(false);
  });

  it('that enabling should subscribe the browser and hand the subscription to the service', async () => {
    // given
    const { store, andy, web } = createStore();

    // when
    await store.enable();

    // then
    expect(web.subscribe).toHaveBeenCalledWith('public-key');
    expect(andy.PUT).toHaveBeenCalledWith('/web-push/subscription', { body: PUSH_SUBSCRIPTION });
    expect(store.subscribed).toBe(true);
    expect(store.busy).toBe(false);
    expect(store.failed).toBe(false);
  });

  it('that a refused permission should result into no subscription', async () => {
    // given
    const { store, web } = createStore({ permission: 'denied' });

    // when
    await store.enable();

    // then
    expect(web.subscribe).not.toHaveBeenCalled();
    expect(store.subscribed).toBe(false);
  });

  it('that a service without a key or a refused subscription should result into no subscription', async () => {
    // given
    const noKey = createStore({ key: null });
    const refused = createStore();
    refused.andy.PUT.mockResolvedValueOnce({
      data: undefined,
      error: undefined,
      response: new Response(null, { status: 400 }),
    });

    // when
    await noKey.store.enable();
    await refused.store.enable();

    // then
    expect(noKey.web.subscribe).not.toHaveBeenCalled();
    expect(noKey.store.subscribed).toBe(false);
    expect(refused.store.subscribed).toBe(false);
  });

  it('that a failing browser should result into a failure that the next try resets', async () => {
    // given
    const { store, web } = createStore();
    web.subscribe.mockRejectedValueOnce(new Error('no push service'));

    // when
    await store.enable();

    // then
    expect(store.failed).toBe(true);
    expect(store.busy).toBe(false);

    // when
    await store.enable();

    // then
    expect(store.failed).toBe(false);
    expect(store.subscribed).toBe(true);
  });

  it('that disabling should cancel the subscription and tell the service', async () => {
    // given
    const { store, andy } = createStore({ subscribed: true });
    await store.load();

    // when
    await store.disable();

    // then
    expect(andy.DELETE).toHaveBeenCalledWith('/web-push/subscription', {
      params: { query: { endpoint: PUSH_SUBSCRIPTION.endpoint } },
    });
    expect(store.subscribed).toBe(false);
  });

  it('that disabling without a subscription should not call the service and a failure should be reported', async () => {
    // given
    const { store, andy, web } = createStore();

    // when
    await store.disable();

    // then
    expect(andy.DELETE).not.toHaveBeenCalled();
    expect(store.failed).toBe(false);

    // given
    web.unsubscribe.mockRejectedValueOnce(new Error('broken'));

    // when
    await store.disable();

    // then
    expect(store.failed).toBe(true);
  });
});
