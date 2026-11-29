import { describe, expect, it, vi } from 'vitest';

import { createAndyAlertPushConnector, ALERTS_TOPIC } from './push';

const { createPushConnector } = vi.hoisted(() => ({ createPushConnector: vi.fn() }));

vi.mock('../shared', () => ({ createPushConnector }));

describe('createAndyAlertPushConnector', () => {
  it('that creating the connector should result into a connector for the topic of alerts', () => {
    // given
    const tokenSource = { getUser: () => Promise.resolve(null) };

    // when
    createAndyAlertPushConnector('http://localhost:7083', tokenSource);

    // then
    expect(createPushConnector).toHaveBeenCalledWith('http://localhost:7083', ALERTS_TOPIC, tokenSource);
  });
});
