import { type DirectoryHandle, type HandleStore, hasPermission, writableDirectory, writeFile } from './directory';

function handle(query: PermissionState, request: PermissionState = 'denied', onRequest = vi.fn()): DirectoryHandle {
  return {
    getFileHandle: vi.fn(),
    queryPermission: vi.fn(() => Promise.resolve(query)),
    requestPermission: () => {
      onRequest();
      return Promise.resolve(request);
    },
  };
}

function store(stored?: DirectoryHandle, onSave = vi.fn()): HandleStore {
  return {
    load: () => Promise.resolve(stored),
    save: (saved) => {
      onSave(saved);
      return Promise.resolve();
    },
  };
}

describe('writableDirectory', () => {
  it('that a remembered directory with permission should result into the directory without asking', async () => {
    // given
    const onRequest = vi.fn();
    const remembered = handle('granted', 'denied', onRequest);
    const pick = vi.fn();

    // when
    const directory = await writableDirectory(store(remembered), pick);

    // then
    expect(directory).toBe(remembered);
    expect(pick).not.toHaveBeenCalled();
    expect(onRequest).not.toHaveBeenCalled();
  });

  it('that no remembered directory should result into the chosen and remembered directory', async () => {
    // given
    const chosen = handle('granted');
    const onSave = vi.fn();
    const empty = store(undefined, onSave);

    // when
    const directory = await writableDirectory(empty, () => Promise.resolve(chosen));

    // then
    expect(directory).toBe(chosen);
    expect(onSave).toHaveBeenCalledWith(chosen);
  });

  it('that a remembered directory without permission should result into a request for the permission', async () => {
    // given
    const remembered = handle('prompt', 'granted');

    // when
    const directory = await writableDirectory(store(remembered), vi.fn());

    // then
    expect(directory).toBe(remembered);
  });

  it('that a denied permission should result into no directory', async () => {
    // when
    const directory = await writableDirectory(store(handle('prompt', 'denied')), vi.fn());

    // then
    expect(directory).toBeUndefined();
  });
});

describe('writeFile', () => {
  it('that writing should result into a created, written and closed file', async () => {
    // given
    const writable = { write: vi.fn(() => Promise.resolve()), close: vi.fn(() => Promise.resolve()) };
    const getFileHandle = vi.fn(() => Promise.resolve({ createWritable: () => Promise.resolve(writable) }));
    const directory = { ...handle('granted'), getFileHandle };

    // when
    await writeFile(directory, 'a.txt', 'content');

    // then
    expect(getFileHandle).toHaveBeenCalledWith('a.txt', { create: true });
    expect(writable.write).toHaveBeenCalledWith('content');
    expect(writable.close).toHaveBeenCalled();
  });
});

describe('hasPermission', () => {
  it('that a remembered directory with permission should result into true without asking', async () => {
    // given
    const onRequest = vi.fn();

    // when / then
    expect(await hasPermission(store(handle('granted', 'granted', onRequest)))).toBe(true);
    expect(onRequest).not.toHaveBeenCalled();
  });

  it('that no permission or no remembered directory should result into false', async () => {
    expect(await hasPermission(store(handle('prompt', 'granted')))).toBe(false);
    expect(await hasPermission(store(undefined))).toBe(false);
  });
});
