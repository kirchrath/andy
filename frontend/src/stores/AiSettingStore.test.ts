import { describe, expect, it } from 'vitest';

import { AI_SETTING, fakeAndySettingsClient } from '../test';
import { AiSettingStore } from './AiSettingStore';

function createStore(ai: typeof AI_SETTING | null = AI_SETTING) {
  const andySettings = fakeAndySettingsClient(ai);
  return { store: new AiSettingStore(andySettings.client), andySettings };
}

function status(code: number) {
  return { data: undefined, error: undefined, response: new Response(null, { status: code }) } as never;
}

describe('AiSettingStore', () => {
  it('that loading should result into the setting', async () => {
    // given
    const { store, andySettings } = createStore();

    // when
    await store.load();

    // then
    expect(andySettings.GET).toHaveBeenCalledWith('/settings/ai');
    expect(store.setting).toEqual(AI_SETTING);
    expect(store.loadState).toBe('loaded');
  });

  it('that no setting, a forbidden or a failing request should result into the matching state', async () => {
    // given
    const none = createStore(null);

    // when
    await none.store.load();

    // then
    expect(none.store.setting).toBeNull();
    expect(none.store.loadState).toBe('loaded');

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

  it('that saving should result into the stored setting', async () => {
    // given
    const { store, andySettings } = createStore();

    // when
    const saved = await store.save({ type: 'OLLAMA', model: 'llama3' });

    // then
    expect(saved).toBe(true);
    expect(andySettings.PUT).toHaveBeenCalledWith('/settings/ai', { body: { type: 'OLLAMA', model: 'llama3' } });
    expect(store.setting).toEqual(AI_SETTING);
    expect(store.saving).toBe(false);
  });

  it.each([
    [400, 'invalid'],
    [403, 'forbidden'],
    [500, 'failed'],
  ])('that a refusal with status %s should result into the error %s', async (code, error) => {
    // given
    const { store, andySettings } = createStore();
    andySettings.PUT.mockResolvedValueOnce(status(code));

    // when / then
    expect(await store.save({ type: 'OLLAMA', model: 'x' })).toBe(false);
    expect(store.saveError).toBe(error);
  });

  it('that an unreachable service should result into a failed save and a failed test', async () => {
    // given
    const { store, andySettings } = createStore();
    andySettings.PUT.mockRejectedValueOnce(new Error('offline'));
    andySettings.POST.mockRejectedValueOnce(new Error('offline'));

    // when / then
    expect(await store.save({ type: 'OLLAMA', model: 'x' })).toBe(false);
    expect(store.saveError).toBe('failed');
    await store.test();
    expect(store.saveError).toBe('failed');
    expect(store.testing).toBe(false);
  });

  it('that testing should result into the answer and a refused test into an error', async () => {
    // given
    const { store, andySettings } = createStore();

    // when
    await store.test();

    // then
    expect(andySettings.POST).toHaveBeenCalledWith('/settings/ai/test');
    expect(store.testResult).toEqual({ ok: true, message: 'Hello' });

    // given
    andySettings.POST.mockResolvedValueOnce(status(403));

    // when
    await store.test();

    // then
    expect(store.testResult).toBeNull();
    expect(store.saveError).toBe('forbidden');
  });
});
