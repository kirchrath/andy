import { addButton } from './button';
import type { DirectoryHandle } from './directory';
import { indexedDbHandleStore } from './handleStore';
import { sendToAndy } from './send';

declare global {
  interface Window {
    showDirectoryPicker(options: { mode: 'readwrite' }): Promise<DirectoryHandle>;
  }
}

const store = indexedDbHandleStore(indexedDB);

addButton(document, () =>
  sendToAndy({
    document,
    store,
    pick: () => window.showDirectoryPicker({ mode: 'readwrite' }),
    now: () => new Date(),
  }),
);
