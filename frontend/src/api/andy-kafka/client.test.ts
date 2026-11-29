import { describe, expect, it, vi } from 'vitest';

import { createAndyKafkaClient } from './client';

const { createAuthorizedClient } = vi.hoisted(() => ({ createAuthorizedClient: vi.fn(() => ({})) }));

vi.mock('../shared', () => ({ createAuthorizedClient }));

describe('createAndyKafkaClient', () => {
  it('that creating the client should result into an authorized client for andy-kafka', () => {
    // given
    const tokenSource = { getUser: () => Promise.resolve(null) };

    // when
    createAndyKafkaClient('http://localhost:7088', tokenSource);

    // then
    expect(createAuthorizedClient).toHaveBeenCalledWith('http://localhost:7088', tokenSource);
  });
});
