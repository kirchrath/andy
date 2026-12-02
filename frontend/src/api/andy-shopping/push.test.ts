import { describe, expect, it, vi } from 'vitest';

import { createAndyShoppingPushConnector, SHOPPING_ITEMS_TOPIC } from './push';

const { createPushConnector } = vi.hoisted(() => ({ createPushConnector: vi.fn() }));

vi.mock('../shared', () => ({ createPushConnector }));

describe('createAndyShoppingPushConnector', () => {
  it('that creating the connector should result into a connector for the topic of invoices', () => {
    // given
    const tokenSource = { getUser: () => Promise.resolve(null) };

    // when
    createAndyShoppingPushConnector('http://localhost:7094', tokenSource);

    // then
    expect(createPushConnector).toHaveBeenCalledWith('http://localhost:7094', SHOPPING_ITEMS_TOPIC, tokenSource);
  });
});
