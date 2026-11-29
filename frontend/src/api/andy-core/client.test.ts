import { describe, expect, it, vi } from 'vitest';

import { createAndyCoreClient } from './client';

const { createAuthorizedClient } = vi.hoisted(() => ({ createAuthorizedClient: vi.fn(() => ({})) }));

vi.mock('../shared', () => ({ createAuthorizedClient }));

describe('createAndyCoreClient', () => {
  it('that creating the client should result into an authorized client for andy-core', () => {
    // given
    const tokenSource = { getUser: () => Promise.resolve(null) };

    // when
    createAndyCoreClient('http://localhost:7081', tokenSource);

    // then
    expect(createAuthorizedClient).toHaveBeenCalledWith('http://localhost:7081', tokenSource);
  });
});
