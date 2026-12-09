/** The push subscription of this browser, as the service needs it to send messages to it. */
export interface BrowserPushSubscription {
  endpoint: string;
  p256dh: string;
  auth: string;
}

/** Web Push of the browser: a subscription at the push service of the browser vendor, handled by the service worker. */
export interface WebPushBrowser {
  supported: () => boolean;
  current: () => Promise<BrowserPushSubscription | null>;
  subscribe: (publicKey: string) => Promise<BrowserPushSubscription>;
  /** Returns the endpoint of the subscription that was cancelled, `null` if there was none. */
  unsubscribe: () => Promise<string | null>;
}

const WORKER_PATH = '/sw.js';
const BASE64_BLOCK = 4;

function supported(): boolean {
  return 'serviceWorker' in navigator && 'PushManager' in window;
}

function toBytes(base64Url: string): Uint8Array<ArrayBuffer> {
  const padding = '='.repeat((BASE64_BLOCK - (base64Url.length % BASE64_BLOCK)) % BASE64_BLOCK);
  const raw = atob((base64Url + padding).replace(/-/g, '+').replace(/_/g, '/'));
  return Uint8Array.from(raw, (char) => char.charCodeAt(0));
}

function describe(subscription: PushSubscription): BrowserPushSubscription {
  const { endpoint, keys } = subscription.toJSON();
  return { endpoint: endpoint ?? subscription.endpoint, p256dh: keys?.['p256dh'] ?? '', auth: keys?.['auth'] ?? '' };
}

async function registration(): Promise<ServiceWorkerRegistration> {
  await navigator.serviceWorker.register(WORKER_PATH);
  return await navigator.serviceWorker.ready;
}

export const browserWebPush: WebPushBrowser = {
  supported,
  current: async () => {
    const existing = await (await registration()).pushManager.getSubscription();
    return existing === null ? null : describe(existing);
  },
  subscribe: async (publicKey) =>
    describe(
      await (
        await registration()
      ).pushManager.subscribe({ userVisibleOnly: true, applicationServerKey: toBytes(publicKey) }),
    ),
  unsubscribe: async () => {
    const existing = await (await registration()).pushManager.getSubscription();
    if (existing === null) {
      return null;
    }
    await existing.unsubscribe();
    return existing.endpoint;
  },
};
