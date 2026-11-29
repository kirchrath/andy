import { IDBFactory } from 'fake-indexeddb';

import type { DirectoryHandle } from './directory';
import { indexedDbHandleStore } from './handleStore';

describe('indexedDbHandleStore', () => {
  it('that nothing saved should result into no handle', async () => {
    // when / then
    expect(await indexedDbHandleStore(new IDBFactory()).load()).toBeUndefined();
  });

  it('that a saved handle should result into the same handle after loading', async () => {
    // given
    const store = indexedDbHandleStore(new IDBFactory());
    const handle = { name: 'inbox' } as unknown as DirectoryHandle;

    // when
    await store.save(handle);

    // then
    expect(await store.load()).toEqual(handle);
  });

  it.each([
    [new Error('boom'), 'boom'],
    [null, 'IndexedDB request failed'],
  ])('that a failing request should result into its error', async (error, message) => {
    // given
    const request: Record<string, unknown> = { error };
    const store = indexedDbHandleStore({
      open: () => {
        queueMicrotask(() => {
          (request['onerror'] as () => void)();
        });
        return request;
      },
    } as unknown as IDBFactory);

    // when / then
    await expect(store.load()).rejects.toThrow(message);
  });

  it('that a handle that cannot be stored should result into an error', async () => {
    // given
    const store = indexedDbHandleStore(new IDBFactory());

    // when / then
    await expect(store.save((() => 1) as unknown as DirectoryHandle)).rejects.toThrow();
  });
});
