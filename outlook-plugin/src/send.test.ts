import type { DirectoryHandle, HandleStore } from './directory';
import { sendToAndy } from './send';

const NOW = new Date(2026, 10, 28, 9, 30, 0);

function page(withBody: boolean): Document {
  return new DOMParser().parseFromString(
    `<body>${withBody ? '<div aria-label="Message body">Please pay</div>' : ''}</body>`,
    'text/html',
  );
}

function setup(permission: PermissionState = 'granted') {
  const writable = { write: vi.fn(() => Promise.resolve()), close: vi.fn(() => Promise.resolve()) };
  const getFileHandle = vi.fn(() => Promise.resolve({ createWritable: () => Promise.resolve(writable) }));
  const directory: DirectoryHandle = {
    getFileHandle,
    queryPermission: () => Promise.resolve(permission),
    requestPermission: () => Promise.resolve(permission),
  };
  const store: HandleStore = { load: () => Promise.resolve(directory), save: () => Promise.resolve() };
  return { writable, getFileHandle, store };
}

describe('sendToAndy', () => {
  it('that an open email should result into a written file', async () => {
    // given
    const { writable, getFileHandle, store } = setup();

    // when
    const result = await sendToAndy({ document: page(true), store, pick: vi.fn(), now: () => NOW });

    // then
    expect(result).toBe('sent');
    expect(getFileHandle).toHaveBeenCalledWith(expect.stringMatching(/^20261128-093000-[0-9a-f]{8}\.txt$/), {
      create: true,
    });
    expect(writable.write).toHaveBeenCalledWith('\n\nPlease pay\n');
  });

  it('that no open email should result into no file', async () => {
    // given
    const { getFileHandle, store } = setup();

    // when
    const result = await sendToAndy({ document: page(false), store, pick: vi.fn(), now: () => NOW });

    // then
    expect(result).toBe('no-mail');
    expect(getFileHandle).not.toHaveBeenCalled();
  });

  it('that a denied permission should result into no file', async () => {
    // given
    const { getFileHandle, store } = setup('denied');

    // when
    const result = await sendToAndy({ document: page(true), store, pick: vi.fn(), now: () => NOW });

    // then
    expect(result).toBe('no-permission');
    expect(getFileHandle).not.toHaveBeenCalled();
  });

  it('that a cancelled directory picker should result into cancelled', async () => {
    // given
    const store: HandleStore = { load: () => Promise.resolve(undefined), save: vi.fn() };

    // when
    const result = await sendToAndy({
      document: page(true),
      store,
      pick: () => Promise.reject(new DOMException('closed', 'AbortError')),
      now: () => NOW,
    });

    // then
    expect(result).toBe('cancelled');
  });

  it('that any other error should result into failed', async () => {
    // given
    const store: HandleStore = { load: () => Promise.reject(new Error('broken')), save: vi.fn() };

    // when
    const result = await sendToAndy({ document: page(true), store, pick: vi.fn(), now: () => NOW });

    // then
    expect(result).toBe('failed');
  });
});
