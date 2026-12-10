import { describe, expect, it } from 'vitest';

import { ELEMENT_TYPES, fakeAndySettingsClient } from '../test';
import { ElementTypeStore } from './ElementTypeStore';

function createStore() {
  const andySettings = fakeAndySettingsClient();
  return { store: new ElementTypeStore(andySettings.client), andySettings };
}

function status(code: number) {
  return { data: undefined, error: undefined, response: new Response(null, { status: code }) } as never;
}

describe('ElementTypeStore', () => {
  it('that loading should result into the types', async () => {
    // given
    const { store, andySettings } = createStore();

    // when
    await store.load();

    // then
    expect(andySettings.GET).toHaveBeenCalledWith('/settings/element-types');
    expect(store.items).toEqual(ELEMENT_TYPES);
    expect(store.loadState).toBe('loaded');
  });

  it('that a forbidden, failing or unreachable request should result into the matching state', async () => {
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

  it('that changing a type should result into a request and the new state of that type', async () => {
    // given
    const { store, andySettings } = createStore();
    await store.load();

    // when
    const change = store.setActive('NOTE', true);

    // then
    expect(store.isPending('NOTE')).toBe(true);
    expect(store.isPending('TASK')).toBe(false);

    // when
    await change;

    // then
    expect(andySettings.PUT).toHaveBeenCalledWith('/settings/element-types/{type}', {
      params: { path: { type: 'NOTE' } },
      body: { active: true },
    });
    expect(store.items).toEqual([
      { type: 'TASK', active: true },
      { type: 'NOTE', active: true },
    ]);
    expect(store.isPending('NOTE')).toBe(false);
    expect(store.error).toBe(false);
  });

  it('that a refused or unreachable change should result into an error and the old state', async () => {
    // given
    const { store, andySettings } = createStore();
    await store.load();
    andySettings.PUT.mockResolvedValueOnce(status(500));

    // when
    await store.setActive('NOTE', true);

    // then
    expect(store.error).toBe(true);
    expect(store.items).toEqual(ELEMENT_TYPES);

    // given
    andySettings.PUT.mockRejectedValueOnce(new Error('offline'));

    // when
    await store.setActive('NOTE', true);

    // then
    expect(store.error).toBe(true);
    expect(store.isPending('NOTE')).toBe(false);
  });
});
