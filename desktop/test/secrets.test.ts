import { describe, expect, it, vi } from 'vitest';

import { pushSecret, pushSecrets, recipients } from '../src/secretPush.ts';
import { SecretVault, type Files } from '../src/secrets.ts';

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

describe('SecretVault', () => {
  it('that a new vault should be empty and the file should not hold plain text', async () => {
    // given
    const files = memory();
    const vault = new SecretVault('f', cipher, files);

    // when
    expect(await vault.all()).toEqual([]);
    await vault.save('core', 'ai.WORK', 'sk-1');

    // then
    expect(await vault.all()).toEqual([{ service: 'core', name: 'ai.WORK', value: 'sk-1' }]);
    expect(files.content?.toString().startsWith('enc:')).toBe(true);
  });

  it('that a file that cannot be decrypted should count as empty and be replaced by the next secret', async () => {
    // given
    const files = memory();
    files.content = Buffer.from('from another key');
    const broken = { ...cipher, decrypt: () => Promise.reject(new Error('Error while decrypting')) };
    const vault = new SecretVault('f', broken, files);

    // when
    const before = await vault.all();
    await vault.save('core', 'ai.WORK', 'sk-1');

    // then
    expect(before).toEqual([]);
    expect(files.content.toString()).toBe('enc:[{"service":"core","name":"ai.WORK","value":"sk-1"}]');
  });

  it('that saving a secret again should replace it and keep the others', async () => {
    // given
    const vault = new SecretVault('f', cipher, memory());
    await vault.save('core', 'ai.WORK', 'old');
    await vault.save('mail', 'mail.work', 'pw');
    await vault.save('core', 'ai.PERSONAL', 'other');

    // when
    await vault.save('core', 'ai.WORK', 'new');

    // then
    expect(await vault.all()).toEqual([
      { service: 'mail', name: 'mail.work', value: 'pw' },
      { service: 'core', name: 'ai.PERSONAL', value: 'other' },
      { service: 'core', name: 'ai.WORK', value: 'new' },
    ]);
  });
});

describe('pushSecret', () => {
  it('that a secret should be put to its service through the gateway with the token', async () => {
    // given
    const request = vi.fn(() => Promise.resolve(new Response(null, { status: 204 })));

    // when
    const handedOver = await pushSecret(
      { service: 'mail', name: 'mail.my work', value: 'pw' },
      'http://x',
      't',
      request,
    );

    // then
    expect(handedOver).toBe(true);
    expect(request).toHaveBeenCalledWith('http://x/api/andy-mail/settings/secrets/mail.my%20work', {
      method: 'PUT',
      headers: { Authorization: 'Bearer t', 'Content-Type': 'application/json' },
      body: '{"value":"pw"}',
    });
  });

  it('that a refusing service should result into false and the default fetch should be used without one', async () => {
    // given
    vi.stubGlobal(
      'fetch',
      vi.fn(() => Promise.resolve(new Response(null, { status: 400 }))),
    );

    // when / then
    expect(await pushSecret({ service: 'core', name: 'a', value: 'b' }, 'http://x', 't')).toBe(false);
    vi.unstubAllGlobals();
  });
});

describe('recipients', () => {
  it('that the API key of an AI provider should go to every service that asks a model and others only to their own', () => {
    // when / then
    expect(recipients({ service: 'core', name: 'ai.WORK', value: 'k' })).toEqual([
      { service: 'core', name: 'ai.WORK', value: 'k' },
      { service: 'ask', name: 'ai.WORK', value: 'k' },
    ]);
    expect(recipients({ service: 'mail', name: 'mail.work', value: 'pw' })).toEqual([
      { service: 'mail', name: 'mail.work', value: 'pw' },
    ]);
  });
});

describe('pushSecrets', () => {
  it('that a secret that cannot be handed over should not stop the others', async () => {
    // given
    const request = vi
      .fn<() => Promise<Response>>()
      .mockRejectedValueOnce(new Error('offline'))
      .mockResolvedValueOnce(new Response(null, { status: 400 }))
      .mockResolvedValueOnce(new Response(null, { status: 204 }));
    const entries = [
      { service: 'core', name: 'a', value: '1' },
      { service: 'core', name: 'b', value: '2' },
      { service: 'mail', name: 'c', value: '3' },
    ];

    // when / then
    expect(await pushSecrets(entries, 'http://x', 't', request)).toBe(1);
  });

  it('that an API key of an AI provider should be handed to the core and to ask', async () => {
    // given
    const request = vi.fn<typeof fetch>(() => Promise.resolve(new Response(null, { status: 204 })));

    // when
    const handedOver = await pushSecrets([{ service: 'core', name: 'ai.WORK', value: 'k' }], 'http://x', 't', request);

    // then
    expect(handedOver).toBe(2);
    expect(request.mock.calls.map(([url]) => url)).toEqual([
      'http://x/api/andy-core/settings/secrets/ai.WORK',
      'http://x/api/andy-ask/settings/secrets/ai.WORK',
    ]);
  });

  it('that without a given fetch the global one should be used', async () => {
    // given
    vi.stubGlobal(
      'fetch',
      vi.fn(() => Promise.resolve(new Response(null, { status: 204 }))),
    );

    // when / then
    expect(await pushSecrets([{ service: 'core', name: 'a', value: '1' }], 'http://x', 't')).toBe(1);
    vi.unstubAllGlobals();
  });
});
