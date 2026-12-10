import { describe, expect, it } from 'vitest';

import { formatBytes, formatDateTime } from './format';

describe('format', () => {
  it.each([
    [10485760, '10 MiB'],
    [2147483648, '2 GiB'],
    [1536, '1,536 B'],
    [2048, '2 KiB'],
    [512, '512 B'],
  ])('that %i bytes should result into %s', (bytes, text) => {
    // when / then
    expect(formatBytes(bytes, 'en')).toBe(text);
  });

  it('that a date should result into date and time in the language', () => {
    // when
    const text = formatDateTime('2026-12-01T08:00:00Z', 'de');

    // then
    expect(text).toMatch(/2026/);
  });
});
