import { describe, expect, it, vi } from 'vitest';

import { createAndyAskClient } from './client';

const { createAuthorizedClient } = vi.hoisted(() => ({ createAuthorizedClient: vi.fn(() => ({})) }));
vi.mock('../shared', () => ({ createAuthorizedClient }));

describe('createAndyAskClient', () => {
  it('that creating the client should result into an authorized client for andy-ask', () => {
    // given
    const tokenSource = { getUser: () => Promise.resolve(null) };

    // when
    createAndyAskClient('http://localhost:7091', tokenSource);

    // then
    expect(createAuthorizedClient).toHaveBeenCalledWith('http://localhost:7091', tokenSource);
  });
});
