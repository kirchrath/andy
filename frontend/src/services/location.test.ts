import { afterEach, describe, expect, it, vi } from 'vitest';

import { redirectTo } from './location';

describe('location', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('that redirecting should result into the browser opening the address', () => {
    // given
    const assign = vi.fn();
    vi.stubGlobal('location', { assign });

    // when
    redirectTo('https://accounts.example.org/consent');

    // then
    expect(assign).toHaveBeenCalledWith('https://accounts.example.org/consent');
  });
});
