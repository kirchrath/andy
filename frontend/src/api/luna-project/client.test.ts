import { describe, expect, it, vi } from 'vitest';

import { createLunaProjectClient } from './client';

const { createAuthorizedClient } = vi.hoisted(() => ({ createAuthorizedClient: vi.fn(() => ({})) }));

vi.mock('../shared', () => ({ createAuthorizedClient }));

describe('createLunaProjectClient', () => {
  it('that creating the client should result into an authorized client for luna-project', () => {
    // given
    const tokenSource = { getUser: () => Promise.resolve(null) };

    // when
    createLunaProjectClient('http://localhost:7087', tokenSource);

    // then
    expect(createAuthorizedClient).toHaveBeenCalledWith('http://localhost:7087', tokenSource);
  });
});
