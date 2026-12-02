import { describe, expect, it } from 'vitest';

import { fakeAndyMailClient } from '../test';
import { EmailImportStore } from './EmailImportStore';
import { LifeAreaStore } from './LifeAreaStore';

function createStore() {
  const mail = fakeAndyMailClient();
  const lifeAreaStore = new LifeAreaStore();
  return { store: new EmailImportStore(mail.client, lifeAreaStore), mail, lifeAreaStore };
}

function file(name: string): File {
  return new File(['content'], name);
}

function answer(status: number, data?: { imported: number; alreadyKnown: number; failed: string[] }) {
  return Promise.resolve({ data, error: undefined, response: new Response(null, { status }) });
}

describe('EmailImportStore', () => {
  it('that dropped email files should be handed over with the area of the quick input and the result kept', async () => {
    // given
    const { store, mail, lifeAreaStore } = createStore();
    lifeAreaStore.changeInputArea('WORK');
    mail.POST.mockReturnValueOnce(answer(200, { imported: 1, alreadyKnown: 1, failed: ['b.msg'] }));

    // when
    const importing = store.importFiles([file('a.EML'), file('b.msg'), file('notes.txt')]);
    const importingWhileRunning = store.importing;
    await importing;

    // then
    expect(importingWhileRunning).toBe(true);
    expect(store.importing).toBe(false);
    expect(store.result).toEqual({ imported: 1, alreadyKnown: 1, failed: ['b.msg'] });
    expect(store.error).toBeNull();
    const [path, init] = mail.POST.mock.calls[0] as unknown as [
      string,
      { params: unknown; bodySerializer: () => FormData },
    ];
    expect(path).toBe('/emails/files');
    expect(init.params).toEqual({ query: { area: 'WORK' } });
    expect(
      init
        .bodySerializer()
        .getAll('files')
        .map((entry) => (entry as File).name),
    ).toEqual(['a.EML', 'b.msg']);
  });

  it('that files of other formats only should result into an error and no request', async () => {
    // given
    const { store, mail } = createStore();

    // when
    await store.importFiles([file('notes.txt')]);

    // then
    expect(store.error).toBe('unsupported');
    expect(mail.POST).not.toHaveBeenCalled();
  });

  it('that too large or refused or unreachable imports should result into their error', async () => {
    // given
    const { store, mail } = createStore();
    mail.POST.mockReturnValueOnce(answer(413));

    // when / then
    await store.importFiles([file('a.eml')]);
    expect(store.error).toBe('tooLarge');
    expect(store.result).toBeNull();

    // given
    mail.POST.mockReturnValueOnce(answer(500));

    // when / then
    await store.importFiles([file('a.eml')]);
    expect(store.error).toBe('failed');

    // given
    mail.POST.mockRejectedValueOnce(new Error('offline'));

    // when / then
    await store.importFiles([file('a.eml')]);
    expect(store.error).toBe('failed');
    expect(store.importing).toBe(false);
  });

  it('that clearing should forget the result and the error', async () => {
    // given
    const { store } = createStore();
    await store.importFiles([file('notes.txt')]);

    // when
    store.clear();

    // then
    expect(store.error).toBeNull();
    expect(store.result).toBeNull();
  });
});
