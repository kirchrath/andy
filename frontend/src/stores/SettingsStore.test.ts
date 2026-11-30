import { describe, expect, it, vi } from 'vitest';

import type { AiSettingListDto, MailSettingListDto } from '../api';
import type { ShellBridge } from '../services';
import { fakeAndyCoreClient, fakeAndyMailClient } from '../test';
import { SettingsStore } from './SettingsStore';

const AI: AiSettingListDto = {
  items: [
    { area: 'PERSONAL', apiKeySet: false },
    { area: 'WORK', apiKeySet: true, data: { type: 'ANTHROPIC', model: 'claude' } },
  ],
};
const MAIL: MailSettingListDto = {
  accounts: [
    {
      name: 'work',
      passwordSet: true,
      data: { username: 'me@x', host: 'imap.x', port: 993, folder: 'INBOX', area: 'WORK' },
    },
  ],
  directories: [{ name: 'outlook', data: { path: '/in', area: 'PERSONAL' } }],
};
const ACCOUNT = { username: 'me@x', host: 'imap.x', port: 993, folder: 'INBOX', area: 'WORK' } as const;

function createStore(shell?: ShellBridge) {
  const core = fakeAndyCoreClient(undefined, AI);
  const mail = fakeAndyMailClient(MAIL);
  const store = new SettingsStore(core.client, mail.client, shell);
  return { store, core, mail };
}

function failure(status = 500) {
  return Promise.resolve({ data: undefined, error: undefined, response: new Response(null, { status }) });
}

describe('SettingsStore', () => {
  it('that loading should result into the AI settings, the accounts and the directories', async () => {
    // given
    const { store } = createStore();

    // when
    await store.load();

    // then
    expect(store.aiItems).toHaveLength(2);
    expect(store.aiMissing).toBe(true);
    expect(store.accounts.map(({ name }) => name)).toEqual(['work']);
    expect(store.directories.map(({ name }) => name)).toEqual(['outlook']);
    expect(store.loading).toBe(false);
    expect(store.loadError).toBe(false);
  });

  it('that a failed or unreachable backend should result into a load error and keep what was loaded', async () => {
    // given
    const { store, core, mail } = createStore();
    await store.load();
    core.GET.mockReturnValueOnce(failure());

    // when
    await store.load();

    // then
    expect(store.loadError).toBe(true);
    expect(store.aiItems).toHaveLength(2);

    // given
    mail.GET.mockReturnValueOnce(failure());

    // when
    await store.load();

    // then
    expect(store.loadError).toBe(true);
    expect(store.accounts).toHaveLength(1);

    // given
    mail.GET.mockRejectedValueOnce(new Error('offline'));

    // when
    await store.load();

    // then
    expect(store.loadError).toBe(true);
    expect(store.loading).toBe(false);
  });

  it('that saving an AI setting with a key should result into the setting and the secret in the service', async () => {
    // given
    const { store, core } = createStore();

    // when
    const saved = await store.saveAi('WORK', { type: 'OPENAI', model: 'gpt' }, 'sk-1');

    // then
    expect(saved).toBe(true);
    expect(core.PUT).toHaveBeenNthCalledWith(1, '/settings/ai/{area}', {
      params: { path: { area: 'WORK' } },
      body: { type: 'OPENAI', model: 'gpt' },
    });
    expect(core.PUT).toHaveBeenNthCalledWith(2, '/settings/secrets/{name}', {
      params: { path: { name: 'ai.WORK' } },
      body: { value: 'sk-1' },
    });
    expect(store.actionError).toBe(false);
    expect(core.GET).toHaveBeenCalledWith('/settings/ai');
  });

  it('that an empty key should result into no secret and a shell into the secret handed to the shell', async () => {
    // given
    const saveSecret = vi.fn(() => Promise.resolve());
    const { store, core } = createStore({ saveSecret });

    // when
    await store.saveAi('WORK', { type: 'OLLAMA', model: 'llama' }, '');
    await store.saveAi('WORK', { type: 'OPENAI', model: 'gpt' }, 'sk-2');

    // then
    expect(core.PUT).toHaveBeenCalledTimes(2);
    expect(saveSecret).toHaveBeenCalledExactlyOnceWith('core', 'ai.WORK', 'sk-2');
  });

  it('that a failing change should result into an action error and false', async () => {
    // given
    const { store, core, mail } = createStore();
    core.PUT.mockReturnValueOnce(failure());
    mail.PUT.mockRejectedValueOnce(new Error('offline'));
    mail.DELETE.mockReturnValueOnce(failure(404));

    // when / then
    expect(await store.saveAi('WORK', { type: 'OLLAMA', model: 'llama' }, '')).toBe(false);
    expect(store.actionError).toBe(true);
    expect(await store.saveDirectory('outlook', { path: '/in', area: 'WORK' })).toBe(false);
    expect(await store.deleteAccount('work')).toBe(false);
    expect(await store.saveDirectory('outlook', { path: '/in', area: 'WORK' })).toBe(true);
    expect(store.actionError).toBe(false);
  });

  it('that a secret the service refuses should result into false', async () => {
    // given
    const { store, core } = createStore();
    core.PUT.mockReturnValueOnce(
      Promise.resolve({ data: undefined, error: undefined, response: new Response(null, { status: 204 }) }),
    );
    core.PUT.mockReturnValueOnce(failure(400));

    // when / then
    expect(await store.saveAi('WORK', { type: 'OPENAI', model: 'gpt' }, 'sk-3')).toBe(false);
  });

  it('that testing should result into the answer of the service or a failure', async () => {
    // given
    const { store, core, mail } = createStore();
    core.POST.mockReturnValueOnce(
      Promise.resolve({ data: { ok: false, message: 'refused' }, error: undefined, response: new Response() }),
    );
    mail.POST.mockRejectedValueOnce(new Error('offline'));

    // when
    await store.testAi('WORK');
    await store.testAccount('work');

    // then
    expect(store.testResults['ai.WORK']).toEqual({ ok: false, message: 'refused' });
    expect(store.testResults['mail.work']).toEqual({ ok: false, message: '' });

    // given
    core.POST.mockReturnValueOnce(failure());
    mail.POST.mockReturnValueOnce(failure());
    await store.testAccount('work');
    expect(store.testResults['mail.work']).toEqual({ ok: false, message: '' });
    mail.POST.mockReturnValueOnce(
      Promise.resolve({ data: { ok: true, message: '' }, error: undefined, response: new Response() }),
    );
    core.POST.mockRejectedValueOnce(new Error('offline'));

    // when
    await store.testAi('WORK');
    await store.testAi('PERSONAL');
    await store.testAccount('work');

    // then
    expect(store.testResults['ai.WORK']).toEqual({ ok: false, message: '' });
    expect(store.testResults['ai.PERSONAL']).toEqual({ ok: false, message: '' });
    expect(store.testResults['mail.work']).toEqual({ ok: true, message: '' });
  });

  it('that saving an account should hand the password over as a secret of the mail service', async () => {
    // given
    const saveSecret = vi.fn(() => Promise.resolve());
    const withShell = createStore({ saveSecret });
    const withoutShell = createStore();

    // when
    await withoutShell.store.saveAccount('work', ACCOUNT, 'pw');
    await withShell.store.saveAccount('work', ACCOUNT, 'pw2');
    await withShell.store.saveAccount('work', ACCOUNT, '');

    // then
    expect(withoutShell.mail.PUT).toHaveBeenNthCalledWith(1, '/settings/mail/accounts/{name}', {
      params: { path: { name: 'work' } },
      body: ACCOUNT,
    });
    expect(withoutShell.mail.PUT).toHaveBeenNthCalledWith(2, '/settings/secrets/{name}', {
      params: { path: { name: 'mail.work' } },
      body: { value: 'pw' },
    });
    expect(saveSecret).toHaveBeenCalledExactlyOnceWith('mail', 'mail.work', 'pw2');
  });

  it('that deleting and saving directories should call the mail service', async () => {
    // given
    const { store, mail } = createStore();

    // when
    expect(await store.deleteAccount('work')).toBe(true);
    expect(await store.saveDirectory('outlook', { path: '/in', area: 'PERSONAL' })).toBe(true);
    expect(await store.deleteDirectory('outlook')).toBe(true);

    // then
    expect(mail.DELETE).toHaveBeenCalledWith('/settings/mail/accounts/{name}', { params: { path: { name: 'work' } } });
    expect(mail.PUT).toHaveBeenCalledWith('/settings/mail/directories/{name}', {
      params: { path: { name: 'outlook' } },
      body: { path: '/in', area: 'PERSONAL' },
    });
    expect(mail.DELETE).toHaveBeenCalledWith('/settings/mail/directories/{name}', {
      params: { path: { name: 'outlook' } },
    });
  });
});
