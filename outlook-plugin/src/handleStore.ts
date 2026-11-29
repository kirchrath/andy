import type { DirectoryHandle, HandleStore } from './directory';

const DATABASE = 'andy-outlook';
const STORE = 'settings';
const KEY = 'directory';

function request<T>(request_: IDBRequest<T>): Promise<T> {
  return new Promise((resolve, reject) => {
    request_.onsuccess = () => {
      resolve(request_.result);
    };
    request_.onerror = () => {
      reject(request_.error ?? new Error('IndexedDB request failed'));
    };
  });
}

async function open(factory: IDBFactory): Promise<IDBDatabase> {
  const opening = factory.open(DATABASE, 1);
  opening.onupgradeneeded = () => {
    opening.result.createObjectStore(STORE);
  };
  return request(opening);
}

/** Directory handles can be stored in IndexedDB as they are, so the user chooses the directory only once. */
export function indexedDbHandleStore(factory: IDBFactory): HandleStore {
  return {
    async load() {
      const database = await open(factory);
      try {
        const value: unknown = await request(database.transaction(STORE).objectStore(STORE).get(KEY));
        return value as DirectoryHandle | undefined;
      } finally {
        database.close();
      }
    },
    async save(handle) {
      const database = await open(factory);
      try {
        await request(database.transaction(STORE, 'readwrite').objectStore(STORE).put(handle, KEY));
      } finally {
        database.close();
      }
    },
  };
}
