import { createAutoPickup } from './autoPickup';
import { addButton, addToggle } from './button';
import { type DirectoryHandle, hasPermission } from './directory';
import { indexedDbHandleStore } from './handleStore';
import { sendToAndy } from './send';
import { createSettings } from './settings';

declare global {
  interface Window {
    showDirectoryPicker(options: { mode: 'readwrite' }): Promise<DirectoryHandle>;
  }
}

const store = indexedDbHandleStore(indexedDB);
const settings = createSettings(localStorage);

const send = () =>
  sendToAndy({
    document,
    store,
    pick: () => window.showDirectoryPicker({ mode: 'readwrite' }),
    now: () => new Date(),
  });

addButton(document, send);

const toggle = addToggle(
  document,
  () => {
    if (pickup.isEnabled()) {
      pickup.disable();
    } else {
      pickup.enable();
    }
  },
  settings.enabled() ? 'on' : 'off',
);

// The pickup has no click to ask for the permission with; it writes only while the directory is allowed.
const pickup = createAutoPickup({
  document,
  settings,
  send: () =>
    sendToAndy({
      document,
      store,
      pick: () => Promise.reject(new DOMException('No directory chosen yet', 'AbortError')),
      now: () => new Date(),
    }),
  hasPermission: () => hasPermission(store),
  onStatus: (status) => {
    toggle.setStatus(status);
  },
  wait: (milliseconds) => new Promise((resolve) => setTimeout(resolve, milliseconds)),
  every: (seconds, action) => {
    const timer = setInterval(action, seconds * 1000);
    return () => {
      clearInterval(timer);
    };
  },
  observe: (target, action) => {
    const observer = new MutationObserver(action);
    observer.observe(target, { childList: true, subtree: true });
    return () => {
      observer.disconnect();
    };
  },
});

pickup.resume();
