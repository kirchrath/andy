import { describe, expect, it } from 'vitest';

import { OAUTH_APPLICATION, fakeAndySettingsClient } from '../test';
import { OAuthApplicationStore } from './OAuthApplicationStore';

function createStore(applications = [OAUTH_APPLICATION]) {
  const andySettings = fakeAndySettingsClient(undefined, undefined, applications);
  return { store: new OAuthApplicationStore(andySettings.client), andySettings };
}

function status(code: number) {
  return { data: undefined, error: undefined, response: new Response(null, { status: code }) } as never;
}

describe('OAuthApplicationStore', () => {
  it('that loading should result into the applications', async () => {
    // given
    const { store, andySettings } = createStore();

    // when
    await store.load();

    // then
    expect(andySettings.GET).toHaveBeenCalledWith('/settings/oauth');
    expect(store.applications).toEqual([OAUTH_APPLICATION]);
    expect(store.applicationOf('GOOGLE')).toEqual(OAUTH_APPLICATION);
    expect(store.loadState).toBe('loaded');
  });

  it('that an empty list should result into no application', async () => {
    // given
    const { store } = createStore([]);

    // when
    await store.load();

    // then
    expect(store.applicationOf('GOOGLE')).toBeUndefined();
  });

  it('that a forbidden or a failing request should result into the matching state', async () => {
    // given
    const { store, andySettings } = createStore();
    andySettings.GET.mockResolvedValueOnce(status(403));

    // when
    await store.load();

    // then
    expect(store.loadState).toBe('forbidden');

    // given
    andySettings.GET.mockResolvedValueOnce(status(500));

    // when
    await store.load();

    // then
    expect(store.loadState).toBe('failed');

    // given
    andySettings.GET.mockRejectedValueOnce(new Error('offline'));

    // when
    await store.load();

    // then
    expect(store.loadState).toBe('failed');
  });

  it('that saving should result into the application replacing the one set before', async () => {
    // given
    const { store, andySettings } = createStore();
    await store.load();

    // when
    const saved = await store.save('GOOGLE', { clientId: 'google-client' });

    // then
    expect(saved).toBe(true);
    expect(andySettings.PUT).toHaveBeenCalledWith('/settings/oauth/{provider}', {
      params: { path: { provider: 'GOOGLE' } },
      body: { clientId: 'google-client' },
    });
    expect(store.applications).toHaveLength(1);
    expect(store.saving).toBe(false);
  });

  it('that a failing save should result into the matching error', async () => {
    // given
    const { store, andySettings } = createStore();

    // when / then
    andySettings.PUT.mockResolvedValueOnce(status(400));
    expect(await store.save('GOOGLE', { clientId: 'x' })).toBe(false);
    expect(store.saveError).toBe('invalid');
    andySettings.PUT.mockResolvedValueOnce(status(403));
    expect(await store.save('GOOGLE', { clientId: 'x' })).toBe(false);
    expect(store.saveError).toBe('forbidden');
    andySettings.PUT.mockResolvedValueOnce(status(500));
    expect(await store.save('GOOGLE', { clientId: 'x' })).toBe(false);
    expect(store.saveError).toBe('failed');
    andySettings.PUT.mockRejectedValueOnce(new Error('offline'));
    expect(await store.save('GOOGLE', { clientId: 'x' })).toBe(false);
    expect(store.saveError).toBe('failed');
  });

  it('that removing should result into no application and a failure into an error', async () => {
    // given
    const { store, andySettings } = createStore();
    await store.load();

    // when
    const removed = await store.remove('GOOGLE');

    // then
    expect(removed).toBe(true);
    expect(andySettings.DELETE).toHaveBeenCalledWith('/settings/oauth/{provider}', {
      params: { path: { provider: 'GOOGLE' } },
    });
    expect(store.applications).toEqual([]);

    // given
    andySettings.DELETE.mockResolvedValueOnce(status(404));

    // when / then
    expect(await store.remove('GOOGLE')).toBe(false);
    expect(store.saveError).toBe('failed');
    andySettings.DELETE.mockRejectedValueOnce(new Error('offline'));
    expect(await store.remove('GOOGLE')).toBe(false);
  });
});
