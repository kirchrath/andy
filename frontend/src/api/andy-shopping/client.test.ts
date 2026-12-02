import { describe, expect, it, vi } from 'vitest';

import { createAndyShoppingClient } from './client';

const { createAuthorizedClient } = vi.hoisted(() => ({ createAuthorizedClient: vi.fn(() => ({})) }));

vi.mock('../shared', () => ({ createAuthorizedClient }));

describe('createAndyShoppingClient', () => {
  it('that creating the client should result into an authorized client for andy-shopping', () => {
    // given
    const tokenSource = { getUser: () => Promise.resolve(null) };

    // when
    createAndyShoppingClient('http://localhost:7094', tokenSource);

    // then
    expect(createAuthorizedClient).toHaveBeenCalledWith('http://localhost:7094', tokenSource);
  });
});
