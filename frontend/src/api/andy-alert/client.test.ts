import { describe, expect, it, vi } from 'vitest';

import { createAndyAlertClient } from './client';

const { createAuthorizedClient } = vi.hoisted(() => ({ createAuthorizedClient: vi.fn(() => ({})) }));

vi.mock('../shared', () => ({ createAuthorizedClient }));

describe('createAndyAlertClient', () => {
  it('that creating the client should result into an authorized client for andy-alert', () => {
    // given
    const tokenSource = { getUser: () => Promise.resolve(null) };

    // when
    createAndyAlertClient('http://localhost:7083', tokenSource);

    // then
    expect(createAuthorizedClient).toHaveBeenCalledWith('http://localhost:7083', tokenSource);
  });
});
