import { describe, expect, it, vi } from 'vitest';

import { createAndyTaskClient } from './client';

const { createAuthorizedClient } = vi.hoisted(() => ({ createAuthorizedClient: vi.fn(() => ({})) }));

vi.mock('../shared', () => ({ createAuthorizedClient }));

describe('createAndyTaskClient', () => {
  it('that creating the client should result into an authorized client for andy-task', () => {
    // given
    const tokenSource = { getUser: () => Promise.resolve(null) };

    // when
    createAndyTaskClient('http://localhost:7082', tokenSource);

    // then
    expect(createAuthorizedClient).toHaveBeenCalledWith('http://localhost:7082', tokenSource);
  });
});
