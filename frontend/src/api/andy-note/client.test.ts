import { describe, expect, it, vi } from 'vitest';

import { createAndyNoteClient } from './client';

const { createAuthorizedClient } = vi.hoisted(() => ({ createAuthorizedClient: vi.fn(() => ({})) }));

vi.mock('../shared', () => ({ createAuthorizedClient }));

describe('createAndyNoteClient', () => {
  it('that creating the client should result into an authorized client for andy-note', () => {
    // given
    const tokenSource = { getUser: () => Promise.resolve(null) };

    // when
    createAndyNoteClient('http://localhost:7084', tokenSource);

    // then
    expect(createAuthorizedClient).toHaveBeenCalledWith('http://localhost:7084', tokenSource);
  });
});
