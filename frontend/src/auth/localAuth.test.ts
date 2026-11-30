import { describe, expect, it } from 'vitest';

import { createLocalAuth, createLocalTokenSource, isLocalMode } from './localAuth';

function fakeWindow(hash: string, stored: Record<string, string> = {}) {
  const replaced: string[] = [];
  return {
    replaced,
    stored,
    win: {
      location: { hash, pathname: '/tasks', search: '?x=1' },
      history: { replaceState: (_state: unknown, _title: string, url: string) => void replaced.push(url) },
      sessionStorage: {
        getItem: (key: string) => stored[key] ?? null,
        setItem: (key: string, value: string) => void (stored[key] = value),
      },
    },
  };
}

describe('local auth', () => {
  it('that the mode should be local only for VITE_AUTH_MODE=local', () => {
    expect(isLocalMode({ VITE_AUTH_MODE: 'local' } as ImportMetaEnv)).toBe(true);
    expect(isLocalMode({} as ImportMetaEnv)).toBe(false);
  });

  it('that a token in the address should be kept for the tab and removed from the address', async () => {
    const { win, replaced, stored } = fakeWindow('#token=abc');

    const user = await createLocalTokenSource(win).getUser();

    expect(user).toEqual({ access_token: 'abc' });
    expect(stored['andy.localToken']).toBe('abc');
    expect(replaced).toEqual(['/tasks?x=1']);
  });

  it('that a reload without token in the address should use the kept token', async () => {
    const { win, replaced } = fakeWindow('', { 'andy.localToken': 'kept' });

    expect(await createLocalTokenSource(win).getUser()).toEqual({ access_token: 'kept' });
    expect(replaced).toEqual([]);
  });

  it('that no token at all should result into no user', async () => {
    expect(await createLocalTokenSource(fakeWindow('').win).getUser()).toBeNull();
  });

  it('that the local auth should be signed in without a way to sign out', async () => {
    const auth = createLocalAuth();

    expect(auth.isAuthenticated).toBe(true);
    await expect(auth.signinRedirect()).resolves.toBeUndefined();
    await expect(auth.signoutRedirect()).resolves.toBeUndefined();
  });
});
