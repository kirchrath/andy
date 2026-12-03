import { describe, expect, it, vi } from 'vitest';

import { createAndyInvoiceClient } from './client';

const { createAuthorizedClient } = vi.hoisted(() => ({ createAuthorizedClient: vi.fn(() => ({})) }));

vi.mock('../shared', () => ({ createAuthorizedClient }));

describe('createAndyInvoiceClient', () => {
  it('that creating the client should result into an authorized client for andy-invoice', () => {
    // given
    const tokenSource = { getUser: () => Promise.resolve(null) };

    // when
    createAndyInvoiceClient('http://localhost:7092', tokenSource);

    // then
    expect(createAuthorizedClient).toHaveBeenCalledWith('http://localhost:7092', tokenSource);
  });
});
