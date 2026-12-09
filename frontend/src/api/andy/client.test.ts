import { describe, expect, it, vi } from 'vitest';

import { createAndyClient, createAndyLocalClient } from './client';

const { createAuthorizedClient } = vi.hoisted(() => ({ createAuthorizedClient: vi.fn(() => ({})) }));

vi.mock('../shared', () => ({ createAuthorizedClient }));

describe('createAndyClient', () => {
  it('that creating the client should result into an authorized client for andy', () => {
    // given
    const tokenSource = { getUser: () => Promise.resolve(null) };

    // when
    createAndyClient('http://localhost:7091', tokenSource);

    // then
    expect(createAuthorizedClient).toHaveBeenCalledWith('http://localhost:7091', tokenSource);
  });
});

describe('createAndyLocalClient', () => {
  it('that creating the client should result into an authorized client for the local endpoints', () => {
    // given
    const tokenSource = { getUser: () => Promise.resolve(null) };

    // when
    createAndyLocalClient('/api/andy', tokenSource);

    // then
    expect(createAuthorizedClient).toHaveBeenCalledWith('/api/andy', tokenSource);
  });
});
