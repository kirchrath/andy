import { describe, expect, it, vi } from 'vitest';

import { createAndyAppointmentClient } from './client';

const { createAuthorizedClient } = vi.hoisted(() => ({ createAuthorizedClient: vi.fn(() => ({})) }));

vi.mock('../shared', () => ({ createAuthorizedClient }));

describe('createAndyAppointmentClient', () => {
  it('that creating the client should result into an authorized client for andy-appointment', () => {
    // given
    const tokenSource = { getUser: () => Promise.resolve(null) };

    // when
    createAndyAppointmentClient('http://localhost:7085', tokenSource);

    // then
    expect(createAuthorizedClient).toHaveBeenCalledWith('http://localhost:7085', tokenSource);
  });
});
