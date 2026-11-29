import { describe, expect, it, vi } from 'vitest';

import { createAndyProjectClient } from './client';

const { createAuthorizedClient } = vi.hoisted(() => ({ createAuthorizedClient: vi.fn(() => ({})) }));

vi.mock('../shared', () => ({ createAuthorizedClient }));

describe('createAndyProjectClient', () => {
  it('that creating the client should result into an authorized client for andy-project', () => {
    // given
    const tokenSource = { getUser: () => Promise.resolve(null) };

    // when
    createAndyProjectClient('http://localhost:7087', tokenSource);

    // then
    expect(createAuthorizedClient).toHaveBeenCalledWith('http://localhost:7087', tokenSource);
  });
});
