import { describe, expect, it, vi } from 'vitest';

import { createAndyContractPushConnector, CONTRACTS_TOPIC } from './push';

const { createPushConnector } = vi.hoisted(() => ({ createPushConnector: vi.fn() }));

vi.mock('../shared', () => ({ createPushConnector }));

describe('createAndyContractPushConnector', () => {
  it('that creating the connector should result into a connector for the topic of contracts', () => {
    // given
    const tokenSource = { getUser: () => Promise.resolve(null) };

    // when
    createAndyContractPushConnector('http://localhost:7093', tokenSource);

    // then
    expect(createPushConnector).toHaveBeenCalledWith('http://localhost:7093', CONTRACTS_TOPIC, tokenSource);
  });
});
