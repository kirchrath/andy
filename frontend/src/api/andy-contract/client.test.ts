import { describe, expect, it, vi } from 'vitest';

import { createAndyContractClient } from './client';

const { createAuthorizedClient } = vi.hoisted(() => ({ createAuthorizedClient: vi.fn(() => ({})) }));

vi.mock('../shared', () => ({ createAuthorizedClient }));

describe('createAndyContractClient', () => {
  it('that creating the client should result into an authorized client for andy-contract', () => {
    // given
    const tokenSource = { getUser: () => Promise.resolve(null) };

    // when
    createAndyContractClient('http://localhost:7093', tokenSource);

    // then
    expect(createAuthorizedClient).toHaveBeenCalledWith('http://localhost:7093', tokenSource);
  });
});
