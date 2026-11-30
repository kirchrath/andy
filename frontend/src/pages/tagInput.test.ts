import { describe, expect, it } from 'vitest';

import { MAX_TAG_LENGTH, normalizeTag } from './tagInput';

describe('normalizeTag', () => {
  it('that spaces, case and leading hashes should result into the normalized tag', () => {
    expect(normalizeTag('  ##Two   Words ')).toBe('two words');
  });

  it('that a too long tag should result into a cut tag without trailing space', () => {
    // given
    const raw = `${'a'.repeat(MAX_TAG_LENGTH - 1)} b`;

    // then
    expect(normalizeTag(raw)).toBe('a'.repeat(MAX_TAG_LENGTH - 1));
  });

  it('that only a hash should result into an empty tag', () => {
    expect(normalizeTag(' # ')).toBe('');
  });
});
