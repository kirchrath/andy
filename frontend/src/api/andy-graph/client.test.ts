import { describe, expect, it, vi } from 'vitest';

import { createAndyGraphClient } from './client';

const { createAuthorizedClient } = vi.hoisted(() => ({ createAuthorizedClient: vi.fn(() => ({})) }));

vi.mock('../shared', () => ({ createAuthorizedClient }));

describe('createAndyGraphClient', () => {
  it('that creating the client should result into an authorized client for andy-graph', () => {
    // given
    const tokenSource = { getUser: () => Promise.resolve(null) };

    // when
    createAndyGraphClient('http://localhost:7089', tokenSource);

    // then
    expect(createAuthorizedClient).toHaveBeenCalledWith('http://localhost:7089', tokenSource);
  });
});
