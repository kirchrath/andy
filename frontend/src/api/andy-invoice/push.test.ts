import { describe, expect, it, vi } from 'vitest';

import { createAndyInvoicePushConnector, INVOICES_TOPIC } from './push';

const { createPushConnector } = vi.hoisted(() => ({ createPushConnector: vi.fn() }));

vi.mock('../shared', () => ({ createPushConnector }));

describe('createAndyInvoicePushConnector', () => {
  it('that creating the connector should result into a connector for the topic of invoices', () => {
    // given
    const tokenSource = { getUser: () => Promise.resolve(null) };

    // when
    createAndyInvoicePushConnector('http://localhost:7092', tokenSource);

    // then
    expect(createPushConnector).toHaveBeenCalledWith('http://localhost:7092', INVOICES_TOPIC, tokenSource);
  });
});
