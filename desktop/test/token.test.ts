import { describe, expect, it } from 'vitest';

import { createToken } from '../src/token.ts';

describe('createToken', () => {
  it('that two tokens should differ and be url safe', () => {
    // when
    const first = createToken();
    const second = createToken();

    // then
    expect(first).not.toBe(second);
    expect(first).toMatch(/^[A-Za-z0-9_-]{43}$/);
  });

  it('that the bytes should come from the given source', () => {
    // when / then
    expect(createToken(() => Buffer.alloc(3, 255))).toBe('____');
  });
});
