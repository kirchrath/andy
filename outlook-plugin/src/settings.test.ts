import { createSettings, MAX_SEEN, type KeyValueStorage } from './settings';

function memory(initial: Record<string, string> = {}): KeyValueStorage & { data: Map<string, string> } {
  const data = new Map(Object.entries(initial));
  return {
    data,
    getItem: (key) => data.get(key) ?? null,
    setItem: (key, value) => {
      data.set(key, value);
    },
  };
}

describe('createSettings', () => {
  it('that nothing stored should result into off and nothing seen', () => {
    // when
    const settings = createSettings(memory());

    // then
    expect(settings.enabled()).toBe(false);
    expect(settings.isSeen('a')).toBe(false);
  });

  it('that switching on and off should be remembered', () => {
    // given
    const storage = memory();

    // when
    createSettings(storage).setEnabled(true);

    // then
    expect(createSettings(storage).enabled()).toBe(true);
    createSettings(storage).setEnabled(false);
    expect(createSettings(storage).enabled()).toBe(false);
  });

  it('that marked entries should be seen and marking twice should not duplicate', () => {
    // given
    const storage = memory();
    const settings = createSettings(storage);

    // when
    settings.markSeen('a', 'b');
    settings.markSeen('b', 'c');

    // then
    expect(settings.isSeen('a')).toBe(true);
    expect(settings.isSeen('c')).toBe(true);
    expect(JSON.parse(storage.data.get('andy-auto-pickup-seen') ?? '[]')).toEqual(['a', 'b', 'c']);
  });

  it('that more than the maximum should result into the oldest forgotten', () => {
    // given
    const settings = createSettings(memory());
    const ids = Array.from({ length: MAX_SEEN + 2 }, (_, index) => `id-${String(index)}`);

    // when
    settings.markSeen(...ids);

    // then
    expect(settings.isSeen('id-0')).toBe(false);
    expect(settings.isSeen('id-1')).toBe(false);
    expect(settings.isSeen('id-2')).toBe(true);
    expect(settings.isSeen(`id-${String(MAX_SEEN + 1)}`)).toBe(true);
  });

  it('that damaged stored data should result into nothing seen', () => {
    // given
    const broken = createSettings(memory({ 'andy-auto-pickup-seen': '{not json' }));
    const wrong = createSettings(memory({ 'andy-auto-pickup-seen': '{"a":1}' }));
    const mixed = createSettings(memory({ 'andy-auto-pickup-seen': '["a", 1, null]' }));

    // then
    expect(broken.isSeen('a')).toBe(false);
    expect(wrong.isSeen('a')).toBe(false);
    expect(mixed.isSeen('a')).toBe(true);
  });
});
