import { describe, expect, it } from 'vitest';

import { MasterKey, type Files } from '../src/masterKey.ts';

function memory(): Files & { content?: Buffer } {
  const files: Files & { content?: Buffer } = {
    read: () => Promise.resolve(files.content),
    write: (_file, content) => {
      files.content = content;
      return Promise.resolve();
    },
  };
  return files;
}

const cipher = {
  encrypt: (plain: string) => Promise.resolve(Buffer.from(`enc:${plain}`)),
  decrypt: (encrypted: Buffer) => Promise.resolve(encrypted.toString().slice('enc:'.length)),
};

describe('MasterKey', () => {
  it('that the first start should make a key of 32 bytes and keep it encrypted', async () => {
    // given
    const files = memory();
    const masterKey = new MasterKey('f', cipher, files, (size) => Buffer.alloc(size, 7));

    // when
    const key = await masterKey.load();

    // then
    expect(Buffer.from(key, 'base64')).toEqual(Buffer.alloc(32, 7));
    expect(files.content?.toString()).toBe(`enc:${key}`);
  });

  it('that a later start should read the same key and not make a new one', async () => {
    // given
    const files = memory();
    const first = await new MasterKey('f', cipher, files).load();

    // when
    const second = await new MasterKey('f', cipher, files, () => Buffer.alloc(32, 1)).load();

    // then
    expect(second).toBe(first);
  });
});
